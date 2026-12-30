package pe.redsaludhuamanga.gestionpersonal.service;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import pe.redsaludhuamanga.gestionpersonal.auth.Alcance;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.EstimadoAnualDto;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.RegistroDto;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.RegistroRequest;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.VacacionGanadaRequest;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.VacacionesGanadasRequest;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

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
    @Autowired AdelantoService adelantos;
    @Autowired EntityManager em;
    @MockitoBean Alcance alcance;

    private Integer trabajador;

    @BeforeEach
    void datos() {
        org.mockito.Mockito.when(alcance.verificar(org.mockito.ArgumentMatchers.any())).thenAnswer(i -> i.getArgument(0));
        trabajador = (Integer) em.createNativeQuery("""
                SELECT TOP 1 t.id FROM trabajador t WHERE t.activo = 1 AND NOT EXISTS (SELECT 1 FROM vacacion v WHERE v.trabajador_id = t.id)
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

        registros.actualizar(id, pedir(VACACIONES, 2, 11, 2024), null); // sus propios días no cuentan en contra
        assertEquals(0, saldo(2024, 2026));
        assertThrows(NegocioException.class, () -> registros.actualizar(id, pedir(VACACIONES, 1, 11, 2024), null));

        registros.actualizar(id, pedir(VACACIONES, 1, 4, 2025), null);
        assertEquals(10, saldo(2024, 2026));
        assertEquals(26, saldo(2025, 2026));

        registros.actualizar(id, pedir(ENFERMEDAD, 1, 4, 2025), null);
        assertEquals(30, saldo(2025, 2026));
        assertNull(registros.obtener(id).anioVacaciones());

        registros.actualizar(id, pedir(VACACIONES, 1, 4, 2024), null);
        assertEquals(6, saldo(2024, 2026));
        registros.eliminar(id);
        assertEquals(10, saldo(2024, 2026));
    }

    private static VacacionesGanadasRequest ganadas(int... anios) {
        return new VacacionesGanadasRequest(java.util.Arrays.stream(anios)
                .mapToObj(a -> new VacacionGanadaRequest(a, 30, " ")).toList());
    }

    @Test
    void noAdmiteDiasAnterioresAlInicioDeLabores() {
        em.createNativeQuery("UPDATE trabajador SET fecha_inicio = '2026-06-03', fecha_fin = NULL WHERE id = ?1")
                .setParameter(1, trabajador).executeUpdate();
        em.clear();
        assertEquals(LocalDate.of(2026, 6, 3), trabajadores.obtener(trabajador).fechaInicio());
        rechaza(pedir(ENFERMEDAD, 2, 4, null));
        Integer id = registros.crear(trabajador, pedir(ENFERMEDAD, 3, 4, null), null).id();
        assertThrows(NegocioException.class, () -> registros.actualizar(id, pedir(ENFERMEDAD, 2, 4, null), null));
    }

    @Test
    void todosLosTiposAdmitenSabadosYDomingos() {
        iniciar(LocalDate.of(2023, 1, 1));
        List<Integer> tipos = em.createNativeQuery("SELECT id FROM tipo_registro WHERE id <> 6 ORDER BY id", Integer.class).getResultList();
        assertFalse(tipos.isEmpty());
        for (Integer tipo : tipos) {
            Integer id = registros.crear(trabajador, pedir(tipo, 6, 7, null), null).id(); // sábado y domingo
            assertEquals(2, registros.obtener(id).dias());
            rechaza(pedir(ENFERMEDAD, 7, 8, null)); // el domingo ya está ocupado
            registros.actualizar(id, pedir(tipo, 5, 8, null), null); // de viernes a lunes
            assertEquals(4, registros.obtener(id).dias());
            registros.eliminar(id);
            em.flush();
        }
    }

    private void iniciar(LocalDate inicio) {
        em.createNativeQuery("UPDATE trabajador SET fecha_inicio = ?2, fecha_fin = NULL WHERE id = ?1")
                .setParameter(1, trabajador).setParameter(2, inicio).executeUpdate();
        em.clear();
    }

    @Test
    void losAniosFaltantesEmpiezanEnElDeIngreso() {
        int actual = LocalDate.now().getYear();
        em.createNativeQuery("DELETE FROM vacacion WHERE trabajador_id = ?1").setParameter(1, trabajador).executeUpdate();
        iniciar(LocalDate.of(2025, 10, 1));
        assertEquals(Stream.iterate(2025, a -> a < actual, a -> a + 1).toList(), trabajadores.aniosSinVacaciones(trabajador));
        assertThrows(NegocioException.class, () -> trabajadores.registrarVacaciones(trabajador, ganadas(2024), null));
        iniciar(LocalDate.of(actual, 1, 1));
        assertEquals(List.of(), trabajadores.aniosSinVacaciones(trabajador)); // aún no gana vacaciones de un año anterior
        iniciar(LocalDate.of(2023, 1, 1));
        assertEquals(2024, trabajadores.aniosSinVacaciones(trabajador).getFirst());
    }

    private void sinPendientes(LocalDate inicio) {
        em.createNativeQuery("DELETE FROM vacacion WHERE trabajador_id = ?1").setParameter(1, trabajador).executeUpdate();
        iniciar(inicio);
    }

    private void agregar(int tipo, String desde, String hasta) {
        em.createNativeQuery("INSERT INTO registro (trabajador_id, tipo_id, fecha_desde, fecha_hasta) VALUES (?1, ?2, ?3, ?4)")
                .setParameter(1, trabajador).setParameter(2, tipo).setParameter(3, desde).setParameter(4, hasta).executeUpdate();
    }

    private int estimado(String desde) {
        return adelantos.calcular(trabajador, LocalDate.parse(desde), null).estimado();
    }

    @Test
    void estimaLasVacacionesEnProporcionAlServicio() {
        sinPendientes(LocalDate.of(2023, 1, 1));
        assertEquals(0, estimado("2026-01-01"));
        assertEquals(2, estimado("2026-02-01"));  // 2.5
        assertEquals(15, estimado("2026-07-01"));
        assertEquals(29, estimado("2026-12-30")); // 359 de 360 días
        assertEquals(30, adelantos.calcular(trabajador, LocalDate.of(2026, 7, 1), null).proyeccion());
        iniciar(LocalDate.of(2026, 4, 1));
        assertEquals(7, estimado("2026-07-01")); // tres meses: 7.5
        iniciar(LocalDate.of(2023, 1, 1));
        agregar(ENFERMEDAD, "2026-01-01", "2026-03-01"); // 60 días: sí generan
        assertEquals(15, estimado("2026-07-01"));
        agregar(ENFERMEDAD, "2026-03-02", "2026-03-13"); // 12 más: no
        assertEquals(14, estimado("2026-07-01"));
        agregar(3, "2026-04-01", "2026-04-24"); // 24 días por motivos particulares
        assertEquals(12, estimado("2026-07-01"));
    }

    @Test
    void adelantaSoloSinPendientesYHastaLoGenerado() {
        rechaza(pedir(VACACIONES, 1, 2, 2026)); // tiene 2024 y 2025 pendientes
        sinPendientes(LocalDate.of(2023, 1, 1));
        rechaza(pedir(VACACIONES, 1, 13, 2026)); // al 1 de junio generó 12.5
        Integer id = registros.crear(trabajador, pedir(VACACIONES, 1, 2, 2026), null).id();
        assertEquals(2026, registros.obtener(id).anioVacaciones());
        assertEquals(10, adelantos.calcular(trabajador, LocalDate.of(2026, 6, 3), null).disponibles());
        rechaza(pedir(VACACIONES, 10, 21, 2026)); // 12 + 2 ya adelantados, de 13
        registros.actualizar(id, pedir(VACACIONES, 1, 12, 2026), null); // sus propios días no cuentan en contra
        // Un adelanto con fecha anterior no puede dejar sin respaldo al que ya está registrado
        assertThrows(NegocioException.class, () -> registros.crear(trabajador, new RegistroRequest(VACACIONES,
                LocalDate.of(2026, 5, 4), LocalDate.of(2026, 5, 5), null, 2026), null));
        assertTrue(trabajadores.pendientes(trabajador, 2027).isEmpty()); // el estimado no es saldo ganado
        registros.eliminar(id);
        em.flush();
        assertEquals(12, adelantos.calcular(trabajador, LocalDate.of(2026, 6, 1), null).disponibles());
    }

    @Test
    void alRegistrarLasGanadasSeDescuentaLoAdelantado() {
        sinPendientes(LocalDate.of(2023, 1, 1));
        registros.crear(trabajador, new RegistroRequest(VACACIONES, LocalDate.of(2025, 11, 3), LocalDate.of(2025, 11, 7), null, 2025), null);
        em.flush();
        assertNull(dias(2025)); // los días ganados se ingresan al año siguiente
        assertTrue(trabajadores.aniosSinVacaciones(trabajador).contains(2025)); // sigue faltando registrarlas
        VacacionesGanadasRequest pocas = new VacacionesGanadasRequest(List.of(new VacacionGanadaRequest(2025, 4, null)));
        assertThrows(NegocioException.class, () -> trabajadores.registrarVacaciones(trabajador, pocas, null));
        trabajadores.registrarVacaciones(trabajador, ganadas(2025), null);
        assertEquals(25, saldo(2025, 2026));
        assertEquals(30, dias(2025));
        assertFalse(trabajadores.aniosSinVacaciones(trabajador).contains(2025));
    }

    @Test
    void estimaCadaAnioQueFaltaRegistrar() {
        sinPendientes(LocalDate.of(2024, 7, 1));
        agregar(3, "2025-04-01", "2025-04-24"); // 24 días por motivos particulares: 2 días menos
        registros.crear(trabajador, new RegistroRequest(VACACIONES, LocalDate.of(2025, 11, 3), LocalDate.of(2025, 11, 7), null, 2025), null);
        em.flush();
        assertEquals(List.of(new EstimadoAnualDto(2024, 15, 0), new EstimadoAnualDto(2025, 28, 5)),
                adelantos.estimadosFaltantes(trabajador).stream().filter(e -> e.anio() < 2026).toList());
        trabajadores.registrarVacaciones(trabajador, ganadas(2024), null);
        assertTrue(adelantos.estimadosFaltantes(trabajador).stream().noneMatch(e -> e.anio() == 2024)); // ya no falta
    }

    @Test
    void corrigeLasGanadasSinBajarDeLoUsado() {
        registros.crear(trabajador, pedir(VACACIONES, 1, 5, 2025), null);
        em.flush();
        trabajadores.corregirVacaciones(trabajador, new VacacionGanadaRequest(2025, 12, " RD 1 "));
        assertEquals(7, saldo(2025, 2026));
        assertEquals("RD 1", trabajadores.pendientes(trabajador, 2026).getFirst().documento());
        assertThrows(NegocioException.class, () -> trabajadores.corregirVacaciones(trabajador, new VacacionGanadaRequest(2025, 4, null)));
        trabajadores.corregirVacaciones(trabajador, new VacacionGanadaRequest(2025, 5, null));
        assertEquals(0, saldo(2025, 2026));
        // Ni un año sin registrar ni un adelanto se corrigen: se registran
        assertThrows(NegocioException.class, () -> trabajadores.corregirVacaciones(trabajador, new VacacionGanadaRequest(2023, 30, null)));
        em.createNativeQuery("UPDATE vacacion SET dias = NULL, estado = 3 WHERE trabajador_id = ?1 AND anio = 2024").setParameter(1, trabajador).executeUpdate();
        em.clear();
        assertThrows(NegocioException.class, () -> trabajadores.corregirVacaciones(trabajador, new VacacionGanadaRequest(2024, 30, null)));
        assertEquals(5, adelantos.estimadoDelAnio(trabajador, 2025).adelantados());
    }

    private Object dias(int anio) {
        return em.createNativeQuery("SELECT dias FROM vacacion WHERE trabajador_id = ?1 AND anio = ?2")
                .setParameter(1, trabajador).setParameter(2, anio).getSingleResult();
    }

    @Test
    void unAdelantoNoSePuedePasarAlAnioSiguienteSinRegistrarLasGanadas() {
        sinPendientes(LocalDate.of(2023, 1, 1));
        Integer id = registros.crear(trabajador, new RegistroRequest(VACACIONES, LocalDate.of(2025, 11, 3), LocalDate.of(2025, 11, 7), null, 2025), null).id();
        em.flush();
        assertThrows(NegocioException.class, () -> registros.actualizar(id, pedir(VACACIONES, 1, 5, 2025), null));
        trabajadores.registrarVacaciones(trabajador, ganadas(2025), null);
        registros.actualizar(id, pedir(VACACIONES, 1, 5, 2025), null);
        assertEquals(25, saldo(2025, 2026));
    }

    @Test
    void registraSoloLosAniosQueFaltan() {
        int actual = LocalDate.now().getYear();
        iniciar(LocalDate.of(2023, 1, 1));
        em.createNativeQuery("DELETE FROM vacacion WHERE trabajador_id = ?1").setParameter(1, trabajador).executeUpdate();
        List<Integer> todos = Stream.iterate(2024, a -> a < actual, a -> a + 1).toList();
        assertEquals(todos, trabajadores.aniosSinVacaciones(trabajador));

        List<Integer> quedan = trabajadores.registrarVacaciones(trabajador, ganadas(2025), null);
        assertEquals(todos.stream().filter(a -> a != 2025).toList(), quedan);
        em.flush();
        em.clear();
        assertEquals(quedan, trabajadores.aniosSinVacaciones(trabajador));
        assertEquals(30, saldo(2025, 2026));
        registros.crear(trabajador, pedir(VACACIONES, 1, 5, 2025), null); // ya se pueden usar
        assertEquals(25, saldo(2025, 2026));

        for (VacacionesGanadasRequest malo : List.of(ganadas(2025), ganadas(2024, 2024), ganadas(2023), ganadas(actual), ganadas(2024, 2025))) {
            assertThrows(NegocioException.class, () -> trabajadores.registrarVacaciones(trabajador, malo, null));
        }
        assertEquals(quedan, trabajadores.aniosSinVacaciones(trabajador)); // un año malo no deja registrar los demás
    }
}
