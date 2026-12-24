package pe.redsaludhuamanga.gestionpersonal.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.redsaludhuamanga.gestionpersonal.auth.Alcance;
import pe.redsaludhuamanga.gestionpersonal.domain.Registro;
import pe.redsaludhuamanga.gestionpersonal.domain.TipoRegistro;
import pe.redsaludhuamanga.gestionpersonal.domain.Trabajador;
import pe.redsaludhuamanga.gestionpersonal.domain.VacacionGanada;
import pe.redsaludhuamanga.gestionpersonal.repository.RegistroRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.TipoRegistroRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.VacacionGanadaRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.VacacionUsoRepository;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.RegistroDto;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.RegistroRequest;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class RegistroService {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final RegistroRepository registros;
    private final TipoRegistroRepository tipos;
    private final TrabajadorService trabajadores;
    private final VacacionGanadaRepository vacacionesGanadas;
    private final VacacionUsoRepository usos;
    private final Alcance alcance;

    public RegistroService(RegistroRepository registros, TipoRegistroRepository tipos,
                           TrabajadorService trabajadores, VacacionGanadaRepository vacacionesGanadas,
                           VacacionUsoRepository usos, Alcance alcance) {
        this.registros = registros;
        this.tipos = tipos;
        this.trabajadores = trabajadores;
        this.vacacionesGanadas = vacacionesGanadas;
        this.usos = usos;
        this.alcance = alcance;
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
        VacacionGanada vacacion = validar(t, tipo, req, null);
        Registro r = new Registro(t, tipo, req.fechaDesde(), req.fechaHasta(), limpiar(req.documento()), usuarioId);
        r.usarVacacion(vacacion);
        return RegistroDto.de(registros.save(r));
    }

    @Transactional
    public RegistroDto actualizar(Integer id, RegistroRequest req) {
        Registro r = obtenerEntidad(id);
        TipoRegistro tipo = tipo(req.tipoId());
        VacacionGanada vacacion = validar(r.getTrabajador(), tipo, req, r);
        r.actualizar(tipo, req.fechaDesde(), req.fechaHasta(), limpiar(req.documento()));
        r.usarVacacion(vacacion);
        return RegistroDto.de(r);
    }

    @Transactional
    public void eliminar(Integer id) {
        registros.delete(obtenerEntidad(id));
    }

    // ---------------------------------------------------------------------

    private Registro obtenerEntidad(Integer id) {
        Registro r = registros.findById(id).orElseThrow(() -> NegocioException.noEncontrado("El registro"));
        alcance.verificar(r.getTrabajador());
        return r;
    }

    private TipoRegistro tipo(Integer id) {
        return tipos.findById(id).orElseThrow(() -> NegocioException.noEncontrado("El tipo de registro"));
    }

    private static void validarDiaHabil(TipoRegistro tipo, String campo, LocalDate d) {
        if (!Registro.esFinDeSemana(d)) return;
        throw new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, "Día no permitido",
                "El tipo «" + tipo.getNombre() + "» se registra solo de lunes a viernes"
                + " (los sábados y domingos no se cuentan). La fecha " + campo + " " + DMY.format(d) + " es "
                + (d.getDayOfWeek() == DayOfWeek.SATURDAY ? "sábado" : "domingo")
                + "; elija un día de lunes a viernes. Solo las vacaciones pueden incluir fines de semana.");
    }

    private static String limpiar(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /**
     * Reglas: fechas en orden; salvo vacaciones, solo se cuentan los días de lunes a viernes;
     * sin cruce con otros registros y vacaciones dentro del saldo del año elegido.
     *
     * @param editado registro que se edita (no cuenta para el cruce ni para el saldo) o null si es nuevo
     * @return vacaciones ganadas de las que se descuenta, o null si no es de vacaciones
     */
    private VacacionGanada validar(Trabajador t, TipoRegistro tipo, RegistroRequest req, Registro editado) {
        Integer idExcluido = editado == null ? null : editado.getId();
        LocalDate desde = req.fechaDesde();
        LocalDate hasta = req.fechaHasta();
        if (hasta.isBefore(desde)) {
            throw new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, "Fechas no válidas",
                    "La fecha hasta no puede ser anterior a la fecha desde.");
        }

        // Vacaciones cuentan todos los días; los demás tipos solo de lunes a viernes
        // (pueden abarcar un fin de semana, pero no empezar ni terminar en sábado o domingo).
        if (!tipo.esVacaciones()) {
            validarDiaHabil(tipo, "desde", desde);
            validarDiaHabil(tipo, "hasta", hasta);
        }

        // Hay cruce solo si ambos registros ocupan el mismo día
        // (p. ej. una licencia de lunes a viernes no ocupa el sábado ni el domingo de en medio).
        registros.enRango(t.getId(), desde, hasta).stream()
                .filter(r -> !Objects.equals(r.getId(), idExcluido))
                .filter(r -> desde.datesUntil(hasta.plusDays(1))
                        .anyMatch(d -> Registro.cuentaDia(tipo, d) && r.cuenta(d)))
                .findFirst()
                .ifPresent(r -> {
                    throw new NegocioException(HttpStatus.CONFLICT, "Fechas ocupadas",
                            "Ya existe un registro de " + r.getTipo().getNombre() + " del "
                            + DMY.format(r.getFechaDesde()) + " al " + DMY.format(r.getFechaHasta())
                            + " que se cruza con las fechas indicadas.");
                });

        return tipo.esVacaciones() ? vacacionConSaldo(t, tipo, req, editado) : null;
    }

    /** Vacaciones ganadas del año elegido, si ya se pueden usar y su saldo alcanza para los días solicitados. */
    private VacacionGanada vacacionConSaldo(Trabajador t, TipoRegistro tipo, RegistroRequest req, Registro editado) {
        Integer anio = req.anioVacaciones();
        if (anio == null) {
            throw new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, "Datos incompletos",
                    "Seleccione el año de las vacaciones.");
        }
        // Las de un año se generan el 1 de enero del siguiente: en 2026 se usan las de 2025 y anteriores.
        // Unas vacaciones inactivas solo se aceptan si el registro que se edita ya las usaba.
        VacacionGanada actual = editado == null ? null : editado.getVacacion();
        VacacionGanada v = (anio >= req.fechaDesde().getYear() || anio < 1990 ? Optional.<VacacionGanada>empty()
                : vacacionesGanadas.findByTrabajadorIdAndAnio(t.getId(), anio.shortValue()))
                .filter(x -> x.getEstado() == VacacionGanada.ACTIVO
                        || (actual != null && actual.getId().equals(x.getId())))
                .orElseThrow(() -> new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, "Vacaciones no disponibles",
                        "El trabajador no tiene vacaciones de " + anio + " que se puedan usar en "
                        + req.fechaDesde().getYear() + ". Elija otro año."));

        long saldo = Math.max(0, v.getDias() - usos.usados(v.getId(), editado == null ? null : editado.getId()));
        int solicitados = Registro.contar(tipo, req.fechaDesde(), req.fechaHasta());
        if (solicitados > saldo) {
            throw new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, "Vacaciones no disponibles",
                    "Al trabajador le " + (saldo == 1 ? "queda 1 día" : "quedan " + saldo + " días")
                    + " de las vacaciones de " + anio + " y está solicitando " + solicitados
                    + ". Ajuste las fechas o registre los demás días con otro año.");
        }
        return v;
    }
}
