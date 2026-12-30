package pe.redsaludhuamanga.gestionpersonal.service;

import jakarta.persistence.EntityManager;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.redsaludhuamanga.gestionpersonal.domain.*;
import pe.redsaludhuamanga.gestionpersonal.repository.RegistroRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.TrabajadorRepository;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.CatalogosDto;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.OpcionDto;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.ReingresoRequest;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.TrabajadorDatos;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.TrabajadorDto;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Alta y edición de los datos personales y laborales de los trabajadores (solo para administradores). */
@Service
@Transactional(readOnly = true)
public class DatosTrabajadorService {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Regímenes tal como están guardados en trabajador.regimen_laboral. */
    private static final List<String> REGIMENES = List.of("Regimen 276", "Regimen 1057 (CAS)");

    private final TrabajadorRepository trabajadores;
    private final RegistroRepository registros;
    private final TrabajadorService acceso;
    private final EntityManager em;

    public DatosTrabajadorService(TrabajadorRepository trabajadores, RegistroRepository registros,
                                  TrabajadorService acceso, EntityManager em) {
        this.trabajadores = trabajadores;
        this.registros = registros;
        this.acceso = acceso;
        this.em = em;
    }

    /** Opciones de las listas del formulario. */
    public CatalogosDto catalogos() {
        return new CatalogosDto(opciones(TipoDocumento.class), opciones(Genero.class), opciones(Profesion.class),
                opciones(Cargo.class), opciones(CondicionLaboral.class), opciones(Establecimiento.class), REGIMENES);
    }

    public TrabajadorDatos obtener(Integer id) {
        return TrabajadorDatos.de(acceso.obtenerConInactivos(id));
    }

    @Transactional
    public TrabajadorDto crear(TrabajadorDatos d) {
        return guardar(new Trabajador(), d);
    }

    @Transactional
    public TrabajadorDto actualizar(Integer id, TrabajadorDatos d) {
        return guardar(acceso.obtenerConInactivos(id), d);
    }

    /** Conserva el periodo que terminó y empieza otro, en el mismo o en otro establecimiento. El trabajador queda activo. */
    @Transactional
    public TrabajadorDto reingresar(Integer id, ReingresoRequest r) {
        Trabajador t = acceso.obtenerConInactivos(id);
        if (t.getFechaInicio() != null && r.finAnterior().isBefore(t.getFechaInicio())) {
            throw invalido("Fechas no válidas", "El fin del periodo anterior no puede ser anterior a su inicio ("
                    + DMY.format(t.getFechaInicio()) + ").");
        }
        if (!r.fechaInicio().isAfter(r.finAnterior())) {
            throw invalido("Fechas no válidas", "El reingreso debe ser posterior al fin del periodo anterior.");
        }
        if (registros.existsByTrabajadorIdAndFechaHastaGreaterThan(id, r.finAnterior())) {
            throw invalido("Fecha no permitida", "El trabajador tiene licencias o vacaciones registradas después del fin del periodo anterior.");
        }
        validarRegimen(r.regimenLaboral());
        t.cerrarPeriodo(r.finAnterior());
        t.actualizarLaborales(buscar(Cargo.class, r.cargoId(), "El cargo"),
                buscar(CondicionLaboral.class, r.condicionLaboralId(), "La condición laboral"),
                buscar(Establecimiento.class, r.establecimientoId(), "El establecimiento"),
                r.regimenLaboral(), r.fechaInicio(), null);
        return TrabajadorDto.de(trabajadores.saveAndFlush(t));
    }

    // ---------------------------------------------------------------------

    private static void validarRegimen(String regimen) {
        if (!REGIMENES.contains(regimen)) {
            throw invalido("Datos no válidos", "Seleccione un régimen laboral de la lista.");
        }
    }

    private TrabajadorDto guardar(Trabajador t, TrabajadorDatos d) {
        TipoDocumento tipo = buscar(TipoDocumento.class, d.tipoDocumentoId(), "El tipo de documento");
        String numero = d.dni().trim().toUpperCase(Locale.ROOT);
        validarDocumento(tipo, numero, t.getId());
        validarRegimen(d.regimenLaboral());
        validarFechas(t, d.fechaInicio(), d.fechaFin());

        t.actualizarPersonales(tipo, numero, nombre(d.apellidoPaterno()), nombre(d.apellidoMaterno()), nombre(d.nombres()),
                buscar(Genero.class, d.generoId(), "El género"),
                d.profesionId() == null ? null : buscar(Profesion.class, d.profesionId(), "La profesión"));
        t.actualizarLaborales(buscar(Cargo.class, d.cargoId(), "El cargo"),
                buscar(CondicionLaboral.class, d.condicionLaboralId(), "La condición laboral"),
                buscar(Establecimiento.class, d.establecimientoId(), "El establecimiento"),
                d.regimenLaboral(), d.fechaInicio(), d.fechaFin());
        if (d.activo() != null) t.setActivo(d.activo());
        try {
            return TrabajadorDto.de(trabajadores.saveAndFlush(t));
        } catch (DataIntegrityViolationException e) { // otro administrador registró el mismo documento a la vez
            throw new NegocioException(HttpStatus.CONFLICT, "No se pudo guardar",
                    "Es posible que otro usuario acabe de registrar ese documento. Búsquelo e intente nuevamente.");
        }
    }

    private void validarDocumento(TipoDocumento tipo, String numero, Integer idExcluido) {
        boolean dni = "DNI".equalsIgnoreCase(tipo.getNombre());
        if (!numero.matches(dni ? "\\d{8}" : "[A-Z0-9]{6,12}")) {
            throw invalido("Documento no válido", dni ? "El DNI debe tener 8 dígitos."
                    : "El número de documento debe tener de 6 a 12 letras o números, sin espacios.");
        }
        trabajadores.findByDni(numero).filter(o -> !o.getId().equals(idExcluido)).ifPresent(o -> {
            throw new NegocioException(HttpStatus.CONFLICT, "Documento ya registrado",
                    "El documento " + numero + " pertenece a " + o.getNombreCompleto()
                    + (o.isActivo() ? "." : ", que está inactivo. Búsquelo y edítelo para reactivarlo."));
        });
    }

    /** Las fechas nuevas no pueden dejar fuera del periodo de labores a registros que ya existen. */
    private void validarFechas(Trabajador t, LocalDate inicio, LocalDate fin) {
        // Del personal importado puede no conocerse; una vez que se sabe, no se borra
        if (inicio == null && (t.getId() == null || t.getFechaInicio() != null)) {
            throw invalido("Datos incompletos", "Ingrese la fecha de inicio de labores.");
        }
        if (inicio != null && fin != null && fin.isBefore(inicio)) {
            throw invalido("Fechas no válidas", "El fin de labores no puede ser anterior al inicio.");
        }
        if (t.getId() == null) return;
        LocalDate finAnterior = t.getPeriodosAnteriores().isEmpty() ? null : t.getPeriodosAnteriores().getFirst().getFechaFin();
        if (finAnterior != null && !inicio.isAfter(finAnterior)) {
            throw invalido("Fechas no válidas", "El inicio debe ser posterior al fin del periodo anterior (" + DMY.format(finAnterior) + ").");
        }
        if (inicio != null && !inicio.equals(t.getFechaInicio()) && registros.existsByTrabajadorIdAndFechaDesdeBetween(
                t.getId(), finAnterior == null ? LocalDate.of(1900, 1, 1) : finAnterior.plusDays(1), inicio.minusDays(1))) {
            throw invalido("Fecha no permitida", "El trabajador tiene licencias o vacaciones registradas antes de esa fecha de inicio.");
        }
        if (fin != null && !Objects.equals(fin, t.getFechaFin())
                && registros.existsByTrabajadorIdAndFechaHastaGreaterThan(t.getId(), fin)) {
            throw invalido("Fecha no permitida", "El trabajador tiene licencias o vacaciones registradas después de esa fecha de fin.");
        }
    }

    /** En mayúsculas y sin espacios de más, como el resto del personal; null si está vacío. */
    private static String nombre(String s) {
        return s == null || s.isBlank() ? null : StringUtils.normalizeSpace(s).toUpperCase(Locale.ROOT);
    }

    private <T extends Catalogo> List<OpcionDto> opciones(Class<T> tipo) {
        return em.createQuery("select c from " + tipo.getSimpleName() + " c order by c.nombre", tipo).getResultList()
                .stream().map(c -> new OpcionDto(c.getId(), c.getNombre())).toList();
    }

    private <T> T buscar(Class<T> tipo, Integer id, String nombre) {
        T c = em.find(tipo, id);
        if (c == null) throw NegocioException.noEncontrado(nombre);
        return c;
    }

    private static NegocioException invalido(String titulo, String mensaje) {
        return new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, titulo, mensaje);
    }
}
