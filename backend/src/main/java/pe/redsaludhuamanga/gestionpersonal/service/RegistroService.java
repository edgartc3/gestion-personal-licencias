package pe.redsaludhuamanga.gestionpersonal.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.redsaludhuamanga.gestionpersonal.domain.Registro;
import pe.redsaludhuamanga.gestionpersonal.domain.TipoRegistro;
import pe.redsaludhuamanga.gestionpersonal.domain.Trabajador;
import pe.redsaludhuamanga.gestionpersonal.repository.RegistroRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.TipoRegistroRepository;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.RegistroDto;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.RegistroRequest;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class RegistroService {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final RegistroRepository registros;
    private final TipoRegistroRepository tipos;
    private final TrabajadorService trabajadores;

    public RegistroService(RegistroRepository registros, TipoRegistroRepository tipos,
                           TrabajadorService trabajadores) {
        this.registros = registros;
        this.tipos = tipos;
        this.trabajadores = trabajadores;
    }

    public List<RegistroDto> listar(Integer trabajadorId, LocalDate desde, LocalDate hasta, Integer tipoId) {
        trabajadores.obtenerEntidad(trabajadorId);
        return registros.enRango(trabajadorId, desde, hasta).stream()
                .filter(r -> tipoId == null || r.getTipo().getId().equals(tipoId))
                .sorted(Comparator.comparing(Registro::getFechaDesde).reversed())
                .map(RegistroDto::de)
                .toList();
    }

    public RegistroDto obtener(Integer id) {
        return RegistroDto.de(obtenerEntidad(id));
    }

    @Transactional
    public RegistroDto crear(Integer trabajadorId, RegistroRequest req, Integer usuarioId) {
        Trabajador t = trabajadores.obtenerEntidad(trabajadorId);
        TipoRegistro tipo = tipo(req.tipoId());
        validar(t, tipo, req, null);
        Registro r = new Registro(t, tipo, req.fechaDesde(), req.fechaHasta(), limpiar(req.documento()), usuarioId);
        return RegistroDto.de(registros.save(r));
    }

    @Transactional
    public RegistroDto actualizar(Integer id, RegistroRequest req) {
        Registro r = obtenerEntidad(id);
        TipoRegistro tipo = tipo(req.tipoId());
        validar(r.getTrabajador(), tipo, req, r.getId());
        r.actualizar(tipo, req.fechaDesde(), req.fechaHasta(), limpiar(req.documento()));
        return RegistroDto.de(r);
    }

    @Transactional
    public void eliminar(Integer id) {
        registros.delete(obtenerEntidad(id));
    }

    // ---------------------------------------------------------------------

    private Registro obtenerEntidad(Integer id) {
        return registros.findById(id).orElseThrow(() -> NegocioException.noEncontrado("El registro"));
    }

    private TipoRegistro tipo(Integer id) {
        return tipos.findById(id).orElseThrow(() -> NegocioException.noEncontrado("El tipo de registro"));
    }

    private static String limpiar(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /** Reglas: fechas en orden, sin cruce con otros registros y vacaciones dentro de lo disponible. */
    private void validar(Trabajador t, TipoRegistro tipo, RegistroRequest req, Integer idExcluido) {
        LocalDate desde = req.fechaDesde();
        LocalDate hasta = req.fechaHasta();
        if (hasta.isBefore(desde)) {
            throw new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, "Fechas no válidas",
                    "La fecha hasta no puede ser anterior a la fecha desde.");
        }

        registros.enRango(t.getId(), desde, hasta).stream()
                .filter(r -> !Objects.equals(r.getId(), idExcluido))
                .findFirst()
                .ifPresent(r -> {
                    throw new NegocioException(HttpStatus.CONFLICT, "Fechas ocupadas",
                            "Ya existe un registro de " + r.getTipo().getNombre() + " del "
                            + DMY.format(r.getFechaDesde()) + " al " + DMY.format(r.getFechaHasta())
                            + " que se cruza con las fechas indicadas.");
                });

        if (!tipo.esVacaciones()) {
            return;
        }
        for (int anio = desde.getYear(); anio <= hasta.getYear(); anio++) {
            LocalDate ini = LocalDate.of(anio, 1, 1);
            LocalDate fin = LocalDate.of(anio, 12, 31);
            int usados = registros.enRango(t.getId(), ini, fin).stream()
                    .filter(r -> r.getTipo().esVacaciones() && !Objects.equals(r.getId(), idExcluido))
                    .mapToInt(r -> r.diasDentroDe(ini, fin))
                    .sum();
            int pendientes = Math.max(0, t.getDiasVacaciones() - usados);
            LocalDate a = desde.isAfter(ini) ? desde : ini;
            LocalDate b = hasta.isBefore(fin) ? hasta : fin;
            int solicitados = (int) ChronoUnit.DAYS.between(a, b) + 1;
            if (solicitados > pendientes) {
                throw new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, "Vacaciones no disponibles",
                        "El trabajador solo tiene " + pendientes + " días de vacaciones pendientes en el periodo "
                        + anio + " y está solicitando " + solicitados
                        + ". Ajuste las fechas o elija otro tipo de registro.");
            }
        }
    }
}
