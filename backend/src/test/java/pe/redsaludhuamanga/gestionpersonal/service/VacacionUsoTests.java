package pe.redsaludhuamanga.gestionpersonal.service;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import pe.redsaludhuamanga.gestionpersonal.auth.Alcance;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.RegistroDto;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.RegistroRequest;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** Uso de vacaciones por año. Usa la base local; cada prueba se revierte al terminar. */
@SpringBootTest
@Transactional
class VacacionUsoTests {

    private static final int VACACIONES = 6;
    private static final int ENFERMEDAD = 1;

    @Autowired RegistroService registros;
    @Autowired TrabajadorService trabajadores;
    @Autowired ReporteService reportes;
    @Autowired EntityManager em;
    @MockitoBean Alcance alcance;

    private Integer trabajador;

    @BeforeEach
    void datos() {
        org.mockito.Mockito.when(alcance.verificar(org.mockito.ArgumentMatchers.any())).thenAnswer(i -> i.getArgument(0));
        trabajador = (Integer) em.createNativeQuery("""
                SELECT TOP 1 t.id FROM trabajador t WHERE NOT EXISTS (SELECT 1 FROM vacacion v WHERE v.trabajador_id = t.id)
                AND NOT EXISTS (SELECT 1 FROM registro r WHERE r.trabajador_id = t.id) ORDER BY t.id""").getSingleResult();
        ganar(2024, 10);
        ganar(2025, 30);
    }

    private void ganar(int anio, int dias) {
        em.createNativeQuery("INSERT INTO vacacion (trabajador_id, anio, dias, periodo_desde, periodo_hasta) VALUES (?1, ?2, ?3, ?4, ?5)")
                .setParameter(1, trabajador).setParameter(2, anio).setParameter(3, dias)
                .setParameter(4, LocalDate.of(anio, 1, 1)).setParameter(5, LocalDate.of(anio, 12, 31)).executeUpdate();
    }

    private static RegistroRequest pedir(int tipo, int desde, int hasta, Integer anio) {
        return new RegistroRequest(tipo, LocalDate.of(2026, 6, desde), LocalDate.of(2026, 6, hasta), null, anio);
    }

    /** Días que quedan de un año, leídos de la base. */
    private int saldo(int anio, int anioUso) {
        em.flush();
        em.clear();
        return trabajadores.pendientes(trabajador, anioUso).stream().filter(v -> v.anio() == anio).findFirst().orElseThrow().saldo();
    }

    private void rechaza(RegistroRequest req) {
        assertThrows(NegocioException.class, () -> registros.crear(trabajador, req, null));
    }

    @Test
    void descuentaDelAnioElegidoYNoDelMasAntiguo() {
        RegistroDto r = registros.crear(trabajador, pedir(VACACIONES, 1, 5, 2025), null);
        assertEquals(2025, r.anioVacaciones());
        assertEquals(10, saldo(2024, 2026));
        assertEquals(25, saldo(2025, 2026));
        assertEquals(25, saldo(2025, 2027)); // lo usado en 2026 se sigue restando en 2027
        assertEquals(2025, registros.obtener(r.id()).anioVacaciones());
        assertTrue(reportes.generar(trabajador, null, null, null, null).length > 0);
    }

    @Test
    void bloqueaSiSuperaElSaldoDelAnioElegido() {
        rechaza(pedir(VACACIONES, 1, 11, 2024)); // 11 días de 10, aunque 2025 tenga saldo
        registros.crear(trabajador, pedir(VACACIONES, 1, 10, 2024), null);
        assertEquals(0, saldo(2024, 2026));
        rechaza(pedir(VACACIONES, 20, 20, 2024));
    }

    @Test
    void exigeUnAnioQueSePuedaUsar() {
        ganar(2026, 30);
        rechaza(pedir(VACACIONES, 1, 2, null));
        rechaza(pedir(VACACIONES, 1, 2, 2023)); // no tiene
        rechaza(pedir(VACACIONES, 1, 2, 2026)); // se usan desde 2027
    }

    @Test
    void editarYEliminarDevuelvenLosDias() {
        Integer id = registros.crear(trabajador, pedir(VACACIONES, 1, 10, 2024), null).id();
        assertEquals(0, saldo(2024, 2026));

        registros.actualizar(id, pedir(VACACIONES, 2, 11, 2024)); // sus propios días no cuentan en contra
        assertEquals(0, saldo(2024, 2026));
        assertThrows(NegocioException.class, () -> registros.actualizar(id, pedir(VACACIONES, 1, 11, 2024)));

        registros.actualizar(id, pedir(VACACIONES, 1, 4, 2025));
        assertEquals(10, saldo(2024, 2026));
        assertEquals(26, saldo(2025, 2026));

        registros.actualizar(id, pedir(ENFERMEDAD, 1, 4, 2025));
        assertEquals(30, saldo(2025, 2026));
        assertNull(registros.obtener(id).anioVacaciones());

        registros.actualizar(id, pedir(VACACIONES, 1, 4, 2024));
        assertEquals(6, saldo(2024, 2026));
        registros.eliminar(id);
        assertEquals(10, saldo(2024, 2026));
    }
}
