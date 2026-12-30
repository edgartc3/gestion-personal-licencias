package pe.redsaludhuamanga.gestionpersonal.service;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/** Job del 1 de enero. Usa la base local; cada prueba se revierte al terminar. */
@SpringBootTest
@Transactional
class VacacionesAnualesTests {

    private static final LocalDate ENERO_2027 = LocalDate.of(2027, 1, 1);

    @MockitoSpyBean VacacionesAnualesService servicio;
    @Autowired EntityManager em;

    private final TaskScheduler programador = mock(TaskScheduler.class);
    private VacacionesAnualesJob job;
    private List<Integer> t;

    /** Tres activos: sin vacaciones, con adelanto de 2 días y con las de 2026 puestas por un administrador; y un inactivo. */
    @BeforeEach
    void datos() {
        job = new VacacionesAnualesJob(servicio, programador);
        ejecutar("DELETE FROM job_ejecucion");
        ejecutar("DELETE FROM vacacion_uso WHERE vacacion_id IN (SELECT id FROM vacacion WHERE anio >= 2026)");
        ejecutar("DELETE FROM vacacion WHERE anio >= 2026");
        // Solo quedan activos los de la prueba: el resto no aporta y haría lento el estimado
        t = ids("SELECT TOP 4 id FROM trabajador t WHERE activo = 1 AND NOT EXISTS (SELECT 1 FROM registro r WHERE r.trabajador_id = t.id) ORDER BY id");
        String lista = t.toString().replace('[', '(').replace(']', ')');
        ejecutar("UPDATE trabajador SET activo = 0 WHERE id NOT IN " + lista + " OR id = " + t.get(3));
        ejecutar("UPDATE trabajador SET fecha_inicio = '2023-01-01', fecha_fin = NULL WHERE id IN " + lista);
        vacacion(t.get(1), 2026, "NULL", 3);
        ejecutar("INSERT INTO registro (trabajador_id, tipo_id, fecha_desde, fecha_hasta) VALUES (" + t.get(1) + ", 6, '2026-12-01', '2026-12-02')");
        ejecutar("INSERT INTO vacacion_uso (registro_id, vacacion_id, dias) SELECT r.id, v.id, 2 FROM registro r JOIN vacacion v "
                + "ON v.trabajador_id = r.trabajador_id WHERE v.anio = 2026 AND r.fecha_desde = '2026-12-01' AND r.trabajador_id = " + t.get(1));
        vacacion(t.get(2), 2026, "25", 1);
    }

    private void vacacion(Integer trabajador, int anio, String dias, int estado) {
        ejecutar("INSERT INTO vacacion (trabajador_id, anio, dias, estado, periodo_desde, periodo_hasta) VALUES (%d, %d, %s, %d, '%d-01-01', '%d-12-31')"
                .formatted(trabajador, anio, dias, estado, anio, anio));
    }

    private void ejecutar(String sql) {
        em.createNativeQuery(sql).executeUpdate();
    }

    @SuppressWarnings("unchecked")
    private List<Integer> ids(String sql) {
        return em.createNativeQuery(sql).getResultList();
    }

    /** "días/estado" de cada trabajador en un año, o null si no tiene. */
    private List<String> vacaciones(int anio) {
        em.flush();
        em.clear();
        return t.stream().map(id -> (String) em.createNativeQuery("SELECT MAX(CONCAT(dias, '/', estado)) FROM vacacion WHERE trabajador_id = "
                + id + " AND anio = " + anio).getSingleResult()).toList();
    }

    private String constancia(int anio) {
        em.flush();
        return (String) em.createNativeQuery("SELECT MAX(CONCAT(estado, ' ', intentos, ' ', registrados, ' ', omitidos)) FROM job_ejecucion WHERE anio = "
                + anio).getSingleResult();
    }

    @Test
    void lasDe2026SonTreintaDiasParaLosActivos() {
        job.ejecutar(LocalDate.of(2026, 12, 31)); // todavía no
        assertNull(constancia(2026));
        job.ejecutar(ENERO_2027);
        assertEquals(java.util.Arrays.asList("30/1", "30/1", "25/1", null), vacaciones(2026));
        assertEquals("CORRECTO 1 2 1", constancia(2026));
        assertEquals(2, ((Number) em.createNativeQuery("SELECT SUM(u.dias) FROM vacacion_uso u JOIN vacacion v ON v.id = u.vacacion_id WHERE v.anio = 2026 AND v.trabajador_id = "
                + t.get(1)).getSingleResult()).intValue()); // lo adelantado sigue descontado

        job.ejecutar(ENERO_2027.plusDays(1)); // ya consta: no se repite
        verify(servicio, times(1)).registrar(anyInt());
        verifyNoInteractions(programador); // sin fallas no hay revisión
    }

    @Test
    void desde2027UsaElEstimadoYRecuperaLosAniosPendientes() {
        ejecutar("UPDATE trabajador SET fecha_inicio = '2027-07-01' WHERE id = " + t.get(0));
        ejecutar("INSERT INTO registro (trabajador_id, tipo_id, fecha_desde, fecha_hasta) VALUES (" + t.get(2) + ", 11, '2027-03-01', '2027-04-29')");
        em.clear();
        job.ejecutar(LocalDate.of(2028, 1, 1)); // el servidor estuvo apagado todo 2027
        assertEquals(java.util.Arrays.asList(null, "30/1", "25/1", null), vacaciones(2026)); // el primero ingresó después
        assertEquals(java.util.Arrays.asList("15/1", "30/1", "25/1", null), vacaciones(2027)); // 60 días sin goce: 5 menos
        assertEquals("CORRECTO 1 3 0", constancia(2027));
    }

    @Test
    void siFallaSeRevisaHastaRegistrarYAhiTermina() {
        doThrow(new IllegalStateException("falla de prueba")).when(servicio).registrar(2026);
        ArgumentCaptor<Runnable> revision = ArgumentCaptor.forClass(Runnable.class);
        LocalDate hoy = LocalDate.now();
        try (MockedStatic<LocalDate> reloj = mockStatic(LocalDate.class, CALLS_REAL_METHODS)) {
            reloj.when(LocalDate::now).thenReturn(hoy.getYear() > 2026 ? hoy : ENERO_2027);
            job.ejecutar(ENERO_2027);
            assertEquals("ERROR 1 0 0", constancia(2026));
            verify(programador, times(1)).schedule(revision.capture(), any(Instant.class));
            revision.getValue().run(); // vuelve a fallar: se programa otra
            assertEquals("ERROR 2 0 0", constancia(2026));
            verify(programador, times(2)).schedule(any(Runnable.class), any(Instant.class));
            doCallRealMethod().when(servicio).registrar(2026);
            revision.getValue().run();
        }
        assertEquals("CORRECTO 3 2 1", constancia(2026));
        verify(programador, times(2)).schedule(any(Runnable.class), any(Instant.class)); // ya no se programa más
    }
}
