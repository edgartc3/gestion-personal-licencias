package pe.redsaludhuamanga.gestionpersonal.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.redsaludhuamanga.gestionpersonal.domain.Registro;
import pe.redsaludhuamanga.gestionpersonal.domain.TipoRegistro;
import pe.redsaludhuamanga.gestionpersonal.domain.Trabajador;
import pe.redsaludhuamanga.gestionpersonal.repository.RegistroRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.TipoRegistroRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.TrabajadorRepository;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.IntStream;

@Service
@Transactional(readOnly = true)
public class TrabajadorService {

    private final TrabajadorRepository trabajadores;
    private final TipoRegistroRepository tipos;
    private final RegistroRepository registros;

    public TrabajadorService(TrabajadorRepository trabajadores, TipoRegistroRepository tipos,
                             RegistroRepository registros) {
        this.trabajadores = trabajadores;
        this.tipos = tipos;
        this.registros = registros;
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

    /** Totales por tipo para el mes visible del calendario y para todo el año. */
    public ResumenDto resumen(Integer trabajadorId, int anio, int mes) {
        Trabajador t = obtenerEntidad(trabajadorId);
        YearMonth ym = YearMonth.of(anio, mes);
        LocalDate iniAnio = LocalDate.of(anio, 1, 1);
        LocalDate finAnio = LocalDate.of(anio, 12, 31);
        LocalDate iniMes = ym.atDay(1);
        LocalDate finMes = ym.atEndOfMonth();

        List<Registro> delAnio = registros.enRango(trabajadorId, iniAnio, finAnio);
        List<ResumenTipoDto> porTipo = tipos.findAllByOrderByOrdenAsc().stream().map(tipo -> {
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
        VacacionesDto vacaciones = new VacacionesDto(t.getDiasVacaciones(), vac.diasAnio(),
                Math.max(0, t.getDiasVacaciones() - vac.diasAnio()), vac.diasMes());
        return new ResumenDto(anio, mes, porTipo, vacaciones);
    }

    /** Saldo de vacaciones de los últimos 3 periodos (del año indicado hacia atrás). */
    public List<PeriodoVacacionesDto> vacacionesPorPeriodo(Integer trabajadorId, int anio) {
        Trabajador t = obtenerEntidad(trabajadorId);
        LocalDate desde = LocalDate.of(anio - 2, 1, 1);
        LocalDate hasta = LocalDate.of(anio, 12, 31);
        List<Registro> vacaciones = registros.enRango(trabajadorId, desde, hasta).stream()
                .filter(r -> r.getTipo().esVacaciones())
                .toList();
        return IntStream.iterate(anio, a -> a >= anio - 2, a -> a - 1).mapToObj(a -> {
            LocalDate ini = LocalDate.of(a, 1, 1);
            LocalDate fin = LocalDate.of(a, 12, 31);
            int usados = vacaciones.stream().mapToInt(r -> r.diasDentroDe(ini, fin)).sum();
            int asignados = t.getDiasVacaciones();
            return new PeriodoVacacionesDto(a, asignados, usados, Math.max(0, asignados - usados));
        }).toList();
    }
}
