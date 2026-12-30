package pe.redsaludhuamanga.gestionpersonal.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.redsaludhuamanga.gestionpersonal.domain.JobEjecucion;
import pe.redsaludhuamanga.gestionpersonal.domain.Trabajador;
import pe.redsaludhuamanga.gestionpersonal.domain.VacacionGanada;
import pe.redsaludhuamanga.gestionpersonal.repository.JobEjecucionRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.TrabajadorRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.VacacionGanadaRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.VacacionUsoRepository;

import java.time.LocalDate;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Registra las vacaciones ganadas en un año por todos los trabajadores activos (lo llama {@link VacacionesAnualesJob}). */
@Service
public class VacacionesAnualesService {

    static final String JOB = "VACACIONES_GANADAS";
    /** Primer año que registra el job, con días fijos; los siguientes usan el estimado de cada trabajador. */
    static final int PRIMER_ANIO = 2026;
    static final int DIAS_PRIMER_ANIO = 30;

    private final TrabajadorRepository trabajadores;
    private final VacacionGanadaRepository vacaciones;
    private final VacacionUsoRepository usos;
    private final JobEjecucionRepository ejecuciones;
    private final AdelantoService adelantos;

    public VacacionesAnualesService(TrabajadorRepository trabajadores, VacacionGanadaRepository vacaciones,
                                    VacacionUsoRepository usos, JobEjecucionRepository ejecuciones, AdelantoService adelantos) {
        this.trabajadores = trabajadores;
        this.vacaciones = vacaciones;
        this.usos = usos;
        this.ejecuciones = ejecuciones;
        this.adelantos = adelantos;
    }

    @Transactional(readOnly = true)
    public boolean registrado(int anio) {
        return ejecuciones.findByJobAndAnio(JOB, (short) anio).filter(JobEjecucion::esCorrecto).isPresent();
    }

    /**
     * Inserta las vacaciones del año o, si solo había un adelanto, le pone los días ganados. No cambia las que ya registró
     * un administrador. Se guarda todo junto con la constancia en job_ejecucion, o nada.
     */
    @Transactional
    public JobEjecucion registrar(int anio) {
        Map<Integer, VacacionGanada> existentes = vacaciones.findByAnio((short) anio).stream()
                .collect(Collectors.toMap(v -> v.getTrabajador().getId(), Function.identity()));
        int registrados = 0;
        int omitidos = 0;
        for (Trabajador t : trabajadores.activos(null)) {
            VacacionGanada v = existentes.get(t.getId());
            int dias = v != null && !v.esAdelanto() || !laboro(t, anio) ? 0 : dias(t, anio, v);
            if (dias == 0) { // ya las tiene o no ganó ninguna
                omitidos++;
                continue;
            }
            if (v == null) v = new VacacionGanada(t, anio, dias, null, null);
            else v.registrarGanadas(dias, null);
            v.setObservacion("Registro automático del 1 de enero" + (anio == PRIMER_ANIO ? "" : ": días estimados"));
            vacaciones.save(v);
            registrados++;
        }
        JobEjecucion e = ejecucion(anio);
        e.correcto(registrados, omitidos);
        return ejecuciones.saveAndFlush(e);
    }

    /** Deja constancia del intento fallido, salvo que entretanto ya se haya registrado bien. */
    @Transactional
    public void registrarError(int anio, String mensaje) {
        JobEjecucion e = ejecucion(anio);
        if (e.esCorrecto()) return;
        e.error(mensaje);
        ejecuciones.save(e);
    }

    private JobEjecucion ejecucion(int anio) {
        return ejecuciones.findByJobAndAnio(JOB, (short) anio).orElseGet(() -> new JobEjecucion(JOB, anio));
    }

    /** Si el job se ejecuta con retraso, quien ingresó después de ese año no ganó vacaciones en él. */
    private static boolean laboro(Trabajador t, int anio) {
        LocalDate fin = LocalDate.of(anio, 12, 31);
        return t.getTramos().stream().anyMatch(p -> p.inicio() == null || !p.inicio().isAfter(fin));
    }

    /** Nunca menos que los días que ya adelantó. */
    private int dias(Trabajador t, int anio, VacacionGanada adelanto) {
        if (anio == PRIMER_ANIO) return DIAS_PRIMER_ANIO;
        int usados = adelanto == null ? 0 : (int) usos.usados(adelanto.getId(), null);
        return Math.max(adelantos.estimadoAnual(t, anio), usados);
    }
}
