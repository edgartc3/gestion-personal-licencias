package pe.redsaludhuamanga.gestionpersonal.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.redsaludhuamanga.gestionpersonal.domain.Registro;
import pe.redsaludhuamanga.gestionpersonal.domain.TipoRegistro;
import pe.redsaludhuamanga.gestionpersonal.domain.Trabajador;
import pe.redsaludhuamanga.gestionpersonal.domain.VacacionGanada;
import pe.redsaludhuamanga.gestionpersonal.domain.VacacionUso;
import pe.redsaludhuamanga.gestionpersonal.repository.RegistroRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.VacacionGanadaRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.VacacionUsoRepository;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.AdelantoDto;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.EstimadoAnualDto;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/**
 * Adelanto de vacaciones del año en curso. Regla común a todos los regímenes del Estado (276 y CAS):
 * D. Leg. 1405, arts. 2 y 4, y su reglamento, D.S. 013-2019-PCM, arts. 4, 10 y 11. Son 30 días por año y solo
 * se adelantan los ya generados en proporción al tiempo de servicio.
 */
@Service
@Transactional(readOnly = true)
public class AdelantoService {

    /** Días de enfermedad al año que sí generan vacaciones (reglamento, art. 4.1.c). */
    private static final int MAX_ENFERMEDAD = 60;

    private final RegistroRepository registros;
    private final VacacionGanadaRepository vacaciones;
    private final VacacionUsoRepository usos;
    private final TrabajadorService trabajadores;

    public AdelantoService(RegistroRepository registros, VacacionGanadaRepository vacaciones,
                           VacacionUsoRepository usos, TrabajadorService trabajadores) {
        this.registros = registros;
        this.vacaciones = vacaciones;
        this.usos = usos;
        this.trabajadores = trabajadores;
    }

    /**
     * Días que se pueden adelantar del año de la fecha desde.
     *
     * @param idExcluido registro que se edita (sus días vuelven a estar disponibles) o null
     */
    public AdelantoDto calcular(Integer trabajadorId, LocalDate desde, Integer idExcluido) {
        Trabajador t = trabajadores.obtenerEntidad(trabajadorId);
        int anio = desde.getYear();
        List<VacacionUso> otros = usos.delAnio(trabajadorId, (short) anio).stream()
                .filter(u -> !u.getRegistro().getId().equals(idExcluido)).toList();
        List<VacacionUso> adelantos = otros.stream()
                .filter(u -> u.getRegistro().getFechaDesde().getYear() == anio).toList();

        // En la fecha de cada adelanto, lo tomado hasta entonces no puede superar lo generado: se revisa
        // la fecha pedida y también los adelantos posteriores ya registrados.
        int estimado = estimado(t, desde);
        int disponibles = estimado - tomados(adelantos, desde);
        for (VacacionUso u : adelantos) {
            LocalDate d = u.getRegistro().getFechaDesde();
            if (d.isAfter(desde)) disponibles = Math.min(disponibles, estimado(t, d) - tomados(adelantos, d));
        }
        // Si las ganadas de ese año ya se registraron, tampoco se puede superar su saldo
        Optional<VacacionGanada> fila = vacaciones.consultar(trabajadorId, (short) anio)
                .filter(v -> !v.esAdelanto());
        if (fila.isPresent()) {
            disponibles = Math.min(disponibles, fila.get().getDias() - otros.stream().mapToInt(VacacionUso::getDias).sum());
        }
        boolean tienePendientes = vacaciones.findByTrabajadorIdAndEstadoAndAnioLessThanOrderByAnioDesc(
                        trabajadorId, VacacionGanada.ACTIVO, (short) anio).stream()
                .anyMatch(v -> usos.usados(v.getId(), idExcluido) < v.getDias());
        return new AdelantoDto(anio, estimado, estimadoAnual(t, anio),
                adelantos.stream().mapToInt(VacacionUso::getDias).sum(), Math.max(0, disponibles), tienePendientes);
    }

    /** Estimado del año completo, para cada año sin vacaciones ganadas registradas. */
    public List<EstimadoAnualDto> estimadosFaltantes(Integer trabajadorId) {
        Trabajador t = trabajadores.obtenerEntidad(trabajadorId);
        return trabajadores.aniosSinVacaciones(trabajadorId).stream().map(anio -> estimadoDelAnio(t, anio)).toList();
    }

    /** Estimado de un año completo, esté o no registrado. */
    public EstimadoAnualDto estimadoDelAnio(Integer trabajadorId, int anio) {
        return estimadoDelAnio(trabajadores.obtenerEntidad(trabajadorId), anio);
    }

    private EstimadoAnualDto estimadoDelAnio(Trabajador t, int anio) {
        return new EstimadoAnualDto(anio, estimadoAnual(t, anio),
                usos.delAnio(t.getId(), (short) anio).stream().mapToInt(VacacionUso::getDias).sum());
    }

    /** Valida el adelanto y devuelve las vacaciones de ese año de las que se descuenta (las crea si es el primero). */
    @Transactional
    public VacacionGanada usar(Trabajador t, LocalDate desde, int solicitados, Registro editado, Integer usuarioId) {
        int anio = desde.getYear();
        // Bloquea la fila, si ya existe, antes de calcular el saldo
        VacacionGanada v = vacaciones.findByTrabajadorIdAndAnio(t.getId(), (short) anio).orElse(null);
        boolean yaEraDeEseAnio = editado != null && editado.getVacacion() != null && editado.getVacacion().getAnio() == anio;
        if (v != null && !v.esAdelanto() && v.getEstado() != VacacionGanada.ACTIVO && !yaEraDeEseAnio) {
            throw noDisponible("Las vacaciones de " + anio + " no están activas.");
        }
        AdelantoDto a = calcular(t.getId(), desde, editado == null ? null : editado.getId());
        if (a.tienePendientes() && !yaEraDeEseAnio) {
            throw noDisponible("El trabajador tiene vacaciones pendientes de años anteriores. "
                    + "Úselas antes de adelantar las de " + anio + ".");
        }
        if (solicitados > a.disponibles()) {
            throw noDisponible("Hasta esa fecha el trabajador ha generado " + a.estimado() + " días de vacaciones de " + anio
                    + " y puede adelantar " + a.disponibles() + ". Está solicitando " + solicitados + ".");
        }
        if (v == null) {
            try {
                return vacaciones.saveAndFlush(VacacionGanada.adelanto(t, anio, usuarioId));
            } catch (DataIntegrityViolationException e) { // otro usuario registró el primer adelanto al mismo tiempo
                throw new NegocioException(HttpStatus.CONFLICT, "Intente nuevamente",
                        "Otro usuario acaba de registrar un adelanto de este trabajador.");
            }
        }
        return v;
    }

    private static int tomados(List<VacacionUso> adelantos, LocalDate hasta) {
        return adelantos.stream().filter(u -> !u.getRegistro().getFechaDesde().isAfter(hasta))
                .mapToInt(VacacionUso::getDias).sum();
    }

    /** Días de vacaciones que generó en un año completo, sin comprobar el acceso del usuario (también lo usa el job). */
    int estimadoAnual(Trabajador t, int anio) {
        return estimado(t, LocalDate.of(anio + 1, 1, 1), anio);
    }

    private int estimado(Trabajador t, LocalDate antesDe) {
        return estimado(t, antesDe, antesDe.getYear());
    }

    /** Días de vacaciones del año generados por el tiempo de servicio anterior a una fecha (fracciones, hacia abajo). */
    private int estimado(Trabajador t, LocalDate antesDe, int anio) {
        long servicio = 0;
        long enfermedad = 0;
        long noGeneran = 0;
        for (Trabajador.Tramo tramo : t.getTramos()) { // más de uno si reingresó
            LocalDate ini = LocalDate.of(anio, 1, 1);
            if (tramo.inicio() != null && tramo.inicio().isAfter(ini)) ini = tramo.inicio();
            LocalDate fin = antesDe.minusDays(1);
            if (tramo.fin() != null && tramo.fin().isBefore(fin)) fin = tramo.fin();
            if (fin.isBefore(ini)) continue;

            // Meses de 30 días: cada mes completo genera 2.5 días y el año, 30
            Period p = Period.between(ini, fin.plusDays(1));
            servicio += p.toTotalMonths() * 30 + p.getDays();
            for (Registro r : registros.enRango(t.getId(), ini, fin)) {
                String codigo = r.getTipo().getCodigo();
                long dias = diasCalendario(r, ini, fin);
                if (TipoRegistro.ENFERMEDAD.equals(codigo)) enfermedad += dias;
                else if (TipoRegistro.NO_GENERAN_VACACIONES.contains(codigo)) noGeneran += dias;
            }
        }
        noGeneran += Math.max(0, enfermedad - MAX_ENFERMEDAD);
        return (int) (Math.max(0, servicio - noGeneran) / 12);
    }

    private static long diasCalendario(Registro r, LocalDate ini, LocalDate fin) {
        LocalDate a = r.getFechaDesde().isAfter(ini) ? r.getFechaDesde() : ini;
        LocalDate b = r.getFechaHasta().isBefore(fin) ? r.getFechaHasta() : fin;
        return ChronoUnit.DAYS.between(a, b) + 1;
    }

    private static NegocioException noDisponible(String mensaje) {
        return new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, "Vacaciones no disponibles", mensaje);
    }
}
