package pe.redsaludhuamanga.gestionpersonal.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.redsaludhuamanga.gestionpersonal.domain.Registro;
import pe.redsaludhuamanga.gestionpersonal.domain.TipoRegistro;
import pe.redsaludhuamanga.gestionpersonal.domain.Trabajador;
import pe.redsaludhuamanga.gestionpersonal.domain.VacacionGanada;
import pe.redsaludhuamanga.gestionpersonal.repository.RegistroRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.TipoRegistroRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.TrabajadorRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.VacacionGanadaRepository;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class TrabajadorService {

    private final TrabajadorRepository trabajadores;
    private final TipoRegistroRepository tipos;
    private final RegistroRepository registros;
    private final VacacionGanadaRepository vacacionesGanadas;

    public TrabajadorService(TrabajadorRepository trabajadores, TipoRegistroRepository tipos,
                             RegistroRepository registros, VacacionGanadaRepository vacacionesGanadas) {
        this.trabajadores = trabajadores;
        this.tipos = tipos;
        this.registros = registros;
        this.vacacionesGanadas = vacacionesGanadas;
    }

    public List<TrabajadorDto> buscar(String q) {
        String texto = q == null ? "" : q.trim();
        if (texto.length() < 2) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, "Búsqueda muy corta",
                    "Ingrese al menos 2 caracteres del DNI o de los apellidos y nombres.");
        }
        return trabajadores.buscar(texto).stream().map(TrabajadorDto::de).toList();
    }

    public Trabajador obtenerEntidad(Integer id) {
        return trabajadores.findById(id).orElseThrow(() -> NegocioException.noEncontrado("El trabajador"));
    }

    public TrabajadorDto obtener(Integer id) {
        return TrabajadorDto.de(obtenerEntidad(id));
    }

    /**
     * Totales por tipo para el mes visible del calendario y para todo el año.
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
        VacacionesDto vacaciones = new VacacionesDto(vac.diasAnio(), pendientes(trabajadorId), vac.diasMes());
        return new ResumenDto(anio, mes, porTipo, vacaciones);
    }

    /** Vacaciones ganadas activas (pendientes de goce), del año más reciente al más antiguo. */
    public List<VacacionPendienteDto> pendientes(Integer trabajadorId) {
        return vacacionesGanadas.findByTrabajadorIdAndEstadoOrderByAnioDesc(trabajadorId, VacacionGanada.ACTIVO)
                .stream().map(VacacionPendienteDto::de).toList();
    }
}
