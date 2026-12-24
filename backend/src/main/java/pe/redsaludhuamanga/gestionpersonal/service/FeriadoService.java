package pe.redsaludhuamanga.gestionpersonal.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.redsaludhuamanga.gestionpersonal.domain.Feriado;
import pe.redsaludhuamanga.gestionpersonal.domain.FeriadoFijo;
import pe.redsaludhuamanga.gestionpersonal.repository.FeriadoFijoRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.FeriadoRepository;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.*;

import java.time.LocalDate;
import java.time.Month;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Feriados fijos (plantilla) y feriados de cada año.
 * Los de un año son copias: trasladarlos no cambia la plantilla, y cambiar la plantilla
 * no modifica los años ya generados.
 */
@Service
@Transactional(readOnly = true)
public class FeriadoService {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int ANIO_MIN = 1990;
    private static final int ANIO_MAX = 2100;

    private final FeriadoFijoRepository fijos;
    private final FeriadoRepository feriados;

    public FeriadoService(FeriadoFijoRepository fijos, FeriadoRepository feriados) {
        this.fijos = fijos;
        this.feriados = feriados;
    }

    // ---------- Plantilla ----------
    public List<FeriadoFijoDto> listarFijos() {
        return fijos.findAllByOrderByMesAscDiaAsc().stream().map(FeriadoFijoDto::de).toList();
    }

    @Transactional
    public FeriadoFijoDto crearFijo(FeriadoFijoRequest req) {
        validarFijo(req, null);
        return FeriadoFijoDto.de(fijos.save(new FeriadoFijo(req.mes(), req.dia(), req.nombre().trim())));
    }

    @Transactional
    public FeriadoFijoDto actualizarFijo(Integer id, FeriadoFijoRequest req) {
        FeriadoFijo f = fijo(id);
        validarFijo(req, id);
        f.actualizar(req.mes(), req.dia(), req.nombre().trim());
        return FeriadoFijoDto.de(f);
    }

    /** Los feriados ya generados se conservan (la base deja su feriado_fijo_id en NULL). */
    @Transactional
    public void eliminarFijo(Integer id) {
        fijos.delete(fijo(id));
    }

    // ---------- Feriados de un año ----------
    public List<FeriadoDto> listar(int anio) {
        validarAnio(anio);
        return feriados.findByAnioOrderByFechaAsc((short) anio).stream().map(FeriadoDto::de).toList();
    }

    /**
     * Copia al año los feriados de la plantilla que todavía no tiene. No toca los existentes,
     * así que los trasladados se conservan. Si el día ya lo ocupa otro feriado, se omite y se informa.
     */
    @Transactional
    public GeneracionFeriadosDto generar(int anio, Integer usuarioId) {
        validarAnio(anio);
        Set<Integer> copiados = new HashSet<>();
        Set<LocalDate> ocupadas = new HashSet<>();
        for (Feriado f : feriados.findByAnioOrderByFechaAsc((short) anio)) {
            if (f.getFeriadoFijoId() != null) copiados.add(f.getFeriadoFijoId());
            ocupadas.add(f.getFecha());
        }
        int creados = 0;
        List<String> omitidos = new ArrayList<>();
        for (FeriadoFijo fijo : fijos.findAllByOrderByMesAscDiaAsc()) {
            if (copiados.contains(fijo.getId())) continue;
            LocalDate fecha = fijo.enAnio(anio);
            if (ocupadas.add(fecha)) {
                feriados.save(Feriado.dePlantilla(fijo, anio, usuarioId));
                creados++;
            } else {
                omitidos.add(fijo.getNombre() + " (" + DMY.format(fecha) + ")");
            }
        }
        return new GeneracionFeriadosDto(creados, omitidos);
    }

    @Transactional
    public FeriadoDto crear(FeriadoRequest req, Integer usuarioId) {
        validarAnio(req.fecha().getYear());
        validarFechaLibre(req.fecha(), null);
        return FeriadoDto.de(feriados.save(
                new Feriado(req.fecha(), req.nombre().trim(), limpiar(req.documento()), usuarioId)));
    }

    /** Cambia los datos o traslada el feriado a otro día del mismo año. */
    @Transactional
    public FeriadoDto actualizar(Integer id, FeriadoRequest req) {
        Feriado f = feriado(id);
        if (req.fecha().getYear() != f.getAnio()) {
            throw new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, "Fecha no válida",
                    "El feriado es del año " + f.getAnio() + "; elija un día de ese mismo año.");
        }
        validarFechaLibre(req.fecha(), id);
        f.actualizar(req.fecha(), req.nombre().trim(), limpiar(req.documento()));
        return FeriadoDto.de(f);
    }

    @Transactional
    public void eliminar(Integer id) {
        feriados.delete(feriado(id));
    }

    // ---------------------------------------------------------------------

    private FeriadoFijo fijo(Integer id) {
        return fijos.findById(id).orElseThrow(() -> NegocioException.noEncontrado("El feriado fijo"));
    }

    private Feriado feriado(Integer id) {
        return feriados.findById(id).orElseThrow(() -> NegocioException.noEncontrado("El feriado"));
    }

    private static String limpiar(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static void validarAnio(int anio) {
        if (anio < ANIO_MIN || anio > ANIO_MAX) {
            throw new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, "Año no válido",
                    "Ingrese un año entre " + ANIO_MIN + " y " + ANIO_MAX + ".");
        }
    }

    private void validarFechaLibre(LocalDate fecha, Integer idExcluido) {
        feriados.findByFecha(fecha).filter(o -> !o.getId().equals(idExcluido)).ifPresent(o -> {
            throw new NegocioException(HttpStatus.CONFLICT, "Fecha ocupada",
                    "El " + DMY.format(fecha) + " ya es feriado: " + o.getNombre() + ".");
        });
    }

    private void validarFijo(FeriadoFijoRequest req, Integer idExcluido) {
        int mes = req.mes();
        int dia = req.dia();
        // minLength(): el 29 de febrero no sirve de plantilla porque no existe todos los años
        if (mes < 1 || mes > 12 || dia < 1 || dia > Month.of(mes).minLength()) {
            throw new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, "Día no válido",
                    "El día y el mes deben existir todos los años.");
        }
        fijos.findByMesAndDia((short) mes, (short) dia).filter(o -> !o.getId().equals(idExcluido)).ifPresent(o -> {
            throw new NegocioException(HttpStatus.CONFLICT, "Día ocupado",
                    "La plantilla ya tiene un feriado ese día: " + o.getNombre() + ".");
        });
    }
}
