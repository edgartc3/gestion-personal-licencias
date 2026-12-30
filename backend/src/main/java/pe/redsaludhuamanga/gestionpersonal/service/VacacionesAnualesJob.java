package pe.redsaludhuamanga.gestionpersonal.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pe.redsaludhuamanga.gestionpersonal.domain.JobEjecucion;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Registra las vacaciones ganadas del año que terminó.
 * <ul>
 * <li>Principal: cada 1 de enero a las 00:00.</li>
 * <li>Revisión de fallas: solo existe mientras falte registrar algún año. Se repite cada hora hasta que queda
 * registrado y ahí termina. Al arrancar se comprueba una vez, por si el servidor estuvo apagado el 1 de enero.</li>
 * </ul>
 */
@Component
@EnableScheduling
@ConditionalOnProperty(name = "app.jobs.activos", havingValue = "true", matchIfMissing = true)
public class VacacionesAnualesJob {

    private static final Logger log = LoggerFactory.getLogger(VacacionesAnualesJob.class);

    private static final Duration ESPERA_REVISION = Duration.ofHours(1);

    private final VacacionesAnualesService vacaciones;
    private final TaskScheduler programador;
    private boolean revisionProgramada;

    public VacacionesAnualesJob(VacacionesAnualesService vacaciones, TaskScheduler programador) {
        this.vacaciones = vacaciones;
        this.programador = programador;
    }

    @Scheduled(cron = "0 0 0 1 1 *")
    public void principal() {
        // Con margen: un ajuste del reloj puede adelantarlo unos instantes, todavía en 31 de diciembre
        ejecutar(LocalDateTime.now().plusMinutes(5).toLocalDate());
    }

    @EventListener(ApplicationReadyEvent.class)
    public void alArrancar() {
        ejecutar(LocalDate.now());
    }

    /** Registra lo pendiente; si algo falla, programa la revisión. */
    synchronized void ejecutar(LocalDate hoy) {
        if (ejecutarPendientes(hoy) || revisionProgramada) return;
        programador.schedule(this::revisar, Instant.now().plus(ESPERA_REVISION));
        revisionProgramada = true;
    }

    private synchronized void revisar() {
        revisionProgramada = false;
        ejecutar(LocalDate.now());
    }

    /**
     * Ejecuta el job de cada año terminado que no tenga constancia de haberse registrado correctamente.
     *
     * @return si ya no queda ninguno pendiente
     */
    private boolean ejecutarPendientes(LocalDate hoy) {
        boolean completo = true;
        for (int anio = VacacionesAnualesService.PRIMER_ANIO; anio < hoy.getYear(); anio++) {
            try {
                if (vacaciones.registrado(anio)) continue;
                JobEjecucion e = vacaciones.registrar(anio);
                log.info("Vacaciones ganadas de {}: {} registradas, {} omitidas.", anio, e.getRegistrados(), e.getOmitidos());
            } catch (RuntimeException ex) {
                log.error("No se pudieron registrar las vacaciones ganadas de {}. Se reintentará en una hora.", anio, ex);
                anotarError(anio, ex);
                completo = false;
            }
        }
        return completo;
    }

    private void anotarError(int anio, RuntimeException causa) {
        try {
            vacaciones.registrarError(anio, causa.toString());
        } catch (RuntimeException ex) { // p. ej., sin conexión a la base: queda en el log
            log.error("Tampoco se pudo guardar el error en job_ejecucion.", ex);
        }
    }
}
