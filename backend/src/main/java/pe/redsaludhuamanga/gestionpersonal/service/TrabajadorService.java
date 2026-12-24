package pe.redsaludhuamanga.gestionpersonal.service;

import org.apache.commons.lang3.StringUtils;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@Transactional(readOnly = true)
public class TrabajadorService {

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

    public List<TrabajadorDto> buscar(String q) {
        return trabajadores.buscar(textoBusqueda(q), alcance.establecimientoId()).stream().map(TrabajadorDto::de).toList();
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

    /** Trabajador sobre el que el usuario actual puede operar; si no es de su establecimiento, se rechaza. */
    public Trabajador obtenerEntidad(Integer id) {
        return alcance.verificar(trabajadores.findById(id)
                .orElseThrow(() -> NegocioException.noEncontrado("El trabajador")));
    }

    public TrabajadorDto obtener(Integer id) {
        return TrabajadorDto.de(obtenerEntidad(id));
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
}
