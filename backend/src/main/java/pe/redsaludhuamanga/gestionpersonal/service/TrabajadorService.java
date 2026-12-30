package pe.redsaludhuamanga.gestionpersonal.service;

import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DataIntegrityViolationException;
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
import pe.redsaludhuamanga.gestionpersonal.repository.TrabajadorRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.VacacionGanadaRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.VacacionUsoRepository;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

@Service
@Transactional(readOnly = true)
public class TrabajadorService {

    /** Primer año del que se exige tener registradas las vacaciones ganadas. */
    static final int PRIMER_ANIO_VACACIONES = 2024;

    private final TrabajadorRepository trabajadores;
    private final TipoRegistroRepository tipos;
    private final RegistroRepository registros;
    private final VacacionGanadaRepository vacacionesGanadas;
    private final VacacionUsoRepository usos;
    private final Alcance alcance;

    public TrabajadorService(TrabajadorRepository trabajadores, TipoRegistroRepository tipos,
                             RegistroRepository registros, VacacionGanadaRepository vacacionesGanadas,
                             VacacionUsoRepository usos, Alcance alcance) {
        this.trabajadores = trabajadores;
        this.tipos = tipos;
        this.registros = registros;
        this.vacacionesGanadas = vacacionesGanadas;
        this.usos = usos;
        this.alcance = alcance;
    }

    /** El administrador también encuentra a los inactivos, para editarlos o reactivarlos. */
    public List<TrabajadorDto> buscar(String q) {
        return trabajadores.buscar(textoBusqueda(q), alcance.establecimientoId(), alcance.esAdmin()).stream().map(TrabajadorDto::de).toList();
    }

    /**
     * Busca también por establecimiento (alta de usuarios). Cada palabra debe estar en los apellidos, los nombres
     * o el establecimiento, o ser el inicio del documento, en cualquier orden: «belen quispe».
     */
    public List<TrabajadorDto> buscarConEstablecimiento(String q) {
        String[] palabras = normalizar(textoBusqueda(q)).split("\\s+");
        return trabajadores.activos(alcance.establecimientoId()).stream()
                .filter(t -> {
                    String texto = normalizar(t.getApellidos() + " " + t.getNombres() + " " + t.getEstablecimiento().getNombre());
                    return Stream.of(palabras).allMatch(p -> texto.contains(p) || t.getDni().startsWith(p));
                })
                .map(TrabajadorDto::de).toList();
    }

    private static String normalizar(String s) {
        return StringUtils.stripAccents(s).toLowerCase(Locale.ROOT);
    }

    private static String textoBusqueda(String q) {
        String texto = q == null ? "" : q.trim();
        if (texto.length() < 2) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, "Búsqueda muy corta",
                    "Ingrese al menos 2 caracteres del DNI o de los apellidos y nombres.");
        }
        return texto;
    }

    /** Trabajador activo sobre el que el usuario actual puede operar; si no es de su establecimiento, se rechaza. */
    public Trabajador obtenerEntidad(Integer id) {
        return verificar(obtenerConInactivos(id));
    }

    /** Como {@link #obtenerEntidad}, también si está inactivo: solo para editar sus datos. */
    Trabajador obtenerConInactivos(Integer id) {
        return alcance.verificar(trabajadores.findById(id)
                .orElseThrow(() -> NegocioException.noEncontrado("El trabajador")));
    }

    /** El detalle, los registros y las vacaciones de un inactivo no se ven ni se cambian. */
    Trabajador verificar(Trabajador t) {
        alcance.verificar(t);
        if (!t.isActivo()) {
            throw new NegocioException(HttpStatus.FORBIDDEN, "Trabajador inactivo",
                    "No se puede ver el detalle de un trabajador inactivo. Un administrador puede reactivarlo desde la búsqueda.");
        }
        return t;
    }

    public TrabajadorDto obtener(Integer id) {
        return TrabajadorDto.conPeriodos(obtenerEntidad(id));
    }

    /**
     * Totales por tipo para el mes visible del calendario y para todo el año.
     * El saldo de cada año de vacaciones descuenta todos sus usos, sin importar el año en que se tomaron.
     */
    public ResumenDto resumen(Integer trabajadorId, int anio, int mes) {
        obtenerEntidad(trabajadorId);
        YearMonth ym = YearMonth.of(anio, mes);
        LocalDate iniAnio = LocalDate.of(anio, 1, 1);
        LocalDate finAnio = LocalDate.of(anio, 12, 31);
        LocalDate iniMes = ym.atDay(1);
        LocalDate finMes = ym.atEndOfMonth();

        List<Registro> delAnio = registros.enRango(trabajadorId, iniAnio, finAnio);
        List<ResumenTipoDto> porTipo = tipos
                .findAllByOrderByOrdenAsc().
                stream()
                .map(tipo -> {
                    int mesDias = 0;
                    int anioDias = 0;
                    for (Registro r : delAnio) {
                        if (r.getTipo().getId().equals(tipo.getId())) {
                            mesDias += r.diasDentroDe(iniMes, finMes);
                            anioDias += r.diasDentroDe(iniAnio, finAnio);
                        }
                    }
                    return new ResumenTipoDto(TipoRegistroDto.de(tipo), mesDias, anioDias);
                }).toList();

        ResumenTipoDto vac = porTipo.stream()
                .filter(p -> TipoRegistro.VACACIONES.equals(p.tipo().codigo()))
                .findFirst().orElseThrow();
        VacacionesDto vacaciones = new VacacionesDto(vac.diasAnio(), pendientes(trabajadorId, anio), vac.diasMes());
        return new ResumenDto(anio, mes, porTipo, vacaciones);
    }

    /**
     * Vacaciones ganadas activas que se pueden usar en un año, del más reciente al más antiguo.
     * Las de un año se generan el 1 de enero del siguiente: en 2026 se usan las de 2025 y anteriores.
     */
    public List<VacacionPendienteDto> pendientes(Integer trabajadorId, int anioUso) {
        obtenerEntidad(trabajadorId);
        Map<Integer, Long> usados = usos.usadosPorVacacion(trabajadorId).stream()
                .collect(Collectors.toMap(VacacionUsoRepository.Usados::getVacacionId, VacacionUsoRepository.Usados::getDias));
        return vacacionesGanadas
                .findByTrabajadorIdAndEstadoAndAnioLessThanOrderByAnioDesc(trabajadorId, VacacionGanada.ACTIVO, (short) anioUso)
                .stream().map(v -> VacacionPendienteDto.de(v, usados.getOrDefault(v.getId(), 0L).intValue())).toList();
    }

    /**
     * Años sin vacaciones ganadas registradas, hasta el anterior al actual. Empieza en el año en que el trabajador
     * inició sus labores, pero nunca antes de {@link #PRIMER_ANIO_VACACIONES} (también si no se conoce el inicio).
     * Si reingresó, no cuentan los años en que no laboró.
     */
    public List<Integer> aniosSinVacaciones(Integer trabajadorId) {
        Trabajador t = obtenerEntidad(trabajadorId);
        LocalDate inicio = t.getFechaInicio(); // del periodo actual
        Set<Integer> registrados = vacacionesGanadas.anios(trabajadorId).stream()
                .map(Short::intValue).collect(Collectors.toSet());
        return IntStream.range(PRIMER_ANIO_VACACIONES, LocalDate.now().getYear())
                .filter(a -> inicio == null || a >= inicio.getYear() || t.getPeriodosAnteriores().stream().anyMatch(p ->
                        (p.getFechaInicio() == null || a >= p.getFechaInicio().getYear()) && a <= p.getFechaFin().getYear()))
                .filter(a -> !registrados.contains(a)).boxed().toList();
    }

    /** Registra todos los años pedidos o ninguno. Solo admite los que faltan. */
    @Transactional
    public List<Integer> registrarVacaciones(Integer trabajadorId, VacacionesGanadasRequest req, Integer usuarioId) {
        Trabajador t = obtenerEntidad(trabajadorId);
        Set<Integer> faltan = new HashSet<>(aniosSinVacaciones(trabajadorId));
        for (VacacionGanadaRequest v : req.vacaciones()) {
            if (!faltan.remove(v.anio())) { // también rechaza un año repetido en el pedido
                throw anioNoAdmitido("No se pueden registrar las vacaciones de " + v.anio()
                        + ": ya están registradas o el año no corresponde.");
            }
        }
        try {
            vacacionesGanadas.saveAllAndFlush(req.vacaciones().stream().map(v -> ganada(t, v, usuarioId)).toList());
        } catch (DataIntegrityViolationException e) { // otro administrador lo registró al mismo tiempo
            throw anioNoAdmitido("Alguno de los años ya fue registrado. Actualice la página e intente nuevamente.");
        }
        return faltan.stream().sorted().toList();
    }

    /** Corrige los días y el documento de unas vacaciones ganadas ya registradas (por el job o a mano). */
    @Transactional
    public void corregirVacaciones(Integer trabajadorId, VacacionGanadaRequest req) {
        obtenerEntidad(trabajadorId);
        VacacionGanada v = req.anio() < 1990 || req.anio() > 2100 ? null
                : vacacionesGanadas.findByTrabajadorIdAndAnio(trabajadorId, req.anio().shortValue()).orElse(null);
        if (v == null || v.getEstado() != VacacionGanada.ACTIVO) {
            throw anioNoAdmitido("El trabajador no tiene vacaciones ganadas de " + req.anio() + " que se puedan corregir.");
        }
        validarUsados(v, req);
        if (!v.getDias().equals(req.dias())) {
            v.setObservacion("Días corregidos por un administrador; antes: " + v.getDias());
        }
        v.registrarGanadas(req.dias(), StringUtils.trimToNull(req.documento()));
    }

    /** Los días ganados no pueden ser menos que los ya usados o adelantados. */
    private void validarUsados(VacacionGanada v, VacacionGanadaRequest req) {
        long usados = usos.usados(v.getId(), null);
        if (req.dias() < usados) {
            throw new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, "Días no válidos",
                    "El trabajador ya usó " + usados + " días de " + req.anio() + ": no puede tener menos días ganados.");
        }
    }

    /** Vacaciones nuevas o, si ese año ya tenía adelantos, las mismas con los días ganados de verdad. */
    private VacacionGanada ganada(Trabajador t, VacacionGanadaRequest req, Integer usuarioId) {
        String documento = StringUtils.trimToNull(req.documento());
        VacacionGanada v = vacacionesGanadas.findByTrabajadorIdAndAnio(t.getId(), req.anio().shortValue()).orElse(null);
        if (v == null) return new VacacionGanada(t, req.anio(), req.dias(), documento, usuarioId);
        validarUsados(v, req);
        v.registrarGanadas(req.dias(), documento);
        return v;
    }

    private static NegocioException anioNoAdmitido(String mensaje) {
        return new NegocioException(HttpStatus.CONFLICT, "Año no admitido", mensaje);
    }
}
