package pe.redsaludhuamanga.gestionpersonal.service;

import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.redsaludhuamanga.gestionpersonal.auth.AuthService;
import pe.redsaludhuamanga.gestionpersonal.domain.Establecimiento;
import pe.redsaludhuamanga.gestionpersonal.domain.Rol;
import pe.redsaludhuamanga.gestionpersonal.domain.Trabajador;
import pe.redsaludhuamanga.gestionpersonal.domain.Usuario;
import pe.redsaludhuamanga.gestionpersonal.repository.*;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/** Gestión de los usuarios del sistema (solo para administradores). */
@Service
@Transactional(readOnly = true)
public class UsuarioService {

    /** Límite de BCrypt. */
    private static final int MAX_BYTES_PASSWORD = 72;
    private static final int MIN_PASSWORD = 8;

    private final UsuarioRepository usuarios;
    private final EstablecimientoRepository establecimientos;
    private final RegistroRepository registros;
    private final VacacionGanadaRepository vacacionesGanadas;
    private final FeriadoRepository feriados;
    private final TrabajadorService trabajadores;
    private final AuthService auth;

    public UsuarioService(UsuarioRepository usuarios, EstablecimientoRepository establecimientos,
                          RegistroRepository registros, VacacionGanadaRepository vacacionesGanadas,
                          FeriadoRepository feriados, TrabajadorService trabajadores, AuthService auth) {
        this.usuarios = usuarios;
        this.establecimientos = establecimientos;
        this.registros = registros;
        this.vacacionesGanadas = vacacionesGanadas;
        this.feriados = feriados;
        this.trabajadores = trabajadores;
        this.auth = auth;
    }

    public List<UsuarioDto> listar() {
        return usuarios.findAllByOrderByNombreCompletoAsc().stream().map(UsuarioDto::de).toList();
    }

    public List<EstablecimientoDto> establecimientos() {
        return establecimientos.findAllByOrderByNombreAsc().stream().map(EstablecimientoDto::de).toList();
    }

    /** Datos propuestos para crear el usuario de un trabajador. */
    public SugerenciaUsuarioDto sugerir(Integer trabajadorId) {
        Trabajador t = trabajadores.obtenerEntidad(trabajadorId);
        return new SugerenciaUsuarioDto(t.getNombres() + " " + t.getApellidos(), usernameLibre(t),
                t.getEstablecimiento().getId());
    }

    @Transactional
    public UsuarioDto crear(UsuarioRequest req) {
        if (req.password() == null || req.password().isBlank()) {
            throw invalido("Contraseña obligatoria", "Ingrese una contraseña para el nuevo usuario.");
        }
        validarPassword(req.password());
        validarUsername(req.username(), null);
        return UsuarioDto.de(usuarios.save(new Usuario(req.username().trim(), auth.hash(req.password()),
                req.nombre().trim(), null, req.rol(), establecimiento(req), req.activo())));
    }

    /**
     * Sin contraseña en la petición, se conserva la actual.
     *
     * @param actualId id del administrador que hace el cambio
     * @param token    su sesión, que se mantiene si cambia su propia contraseña
     */
    @Transactional
    public UsuarioDto actualizar(Integer id, UsuarioRequest req, Integer actualId, String token) {
        Usuario u = obtener(id);
        // Así siempre queda al menos un administrador activo: el que hace el cambio
        if (id.equals(actualId) && (req.rol() != Rol.ADMIN || !req.activo())) {
            throw invalido("Operación no permitida", "No puede desactivar su propio usuario ni quitarse el rol de administrador.");
        }
        validarUsername(req.username(), id);
        boolean cambiaPassword = req.password() != null && !req.password().isBlank();
        if (cambiaPassword) {
            validarPassword(req.password());
            u.cambiarPassword(auth.hash(req.password()));
        }
        u.actualizar(req.username().trim(), req.nombre().trim(), req.rol(), establecimiento(req), req.activo());
        if (cambiaPassword || !req.activo()) {
            auth.cerrarSesiones(id, token);
        }
        return UsuarioDto.de(u);
    }

    @Transactional
    public void eliminar(Integer id, Integer actualId) {
        Usuario u = obtener(id);
        if (id.equals(actualId)) {
            throw invalido("Operación no permitida", "No puede eliminar su propio usuario.");
        }
        if (registros.existsByCreadoPor(id) || vacacionesGanadas.existsByCreadoPor(id) || feriados.existsByCreadoPor(id)) {
            throw new NegocioException(HttpStatus.CONFLICT, "No se puede eliminar",
                    "El usuario «" + u.getUsername() + "» creó registros o feriados y debe conservarse como su autor. "
                    + "Desactívelo: ya no podrá iniciar sesión.");
        }
        usuarios.delete(u);
        auth.cerrarSesiones(id, null);
    }

    // ---------------------------------------------------------------------

    private Usuario obtener(Integer id) {
        return usuarios.findById(id).orElseThrow(() -> NegocioException.noEncontrado("El usuario"));
    }

    /**
     * Dos primeras letras del primer nombre + apellido paterno completo, en minúsculas, sin tildes ni espacios
     * (Edgar Tucno Conde → edtucno). Si ya existe, con un correlativo: edtucno1, edtucno2…
     */
    private String usernameLibre(Trabajador t) {
        String nombre = soloLetras(t.getNombres().trim().split("\\s+")[0]);
        String base = StringUtils.left(nombre, 2) + soloLetras(t.getApellidoPaterno());
        String username = base;
        for (int n = 1; usuarios.existsByUsernameIgnoreCase(username); n++) {
            username = base + n;
        }
        return username;
    }

    private static String soloLetras(String s) {
        return StringUtils.stripAccents(s).toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
    }

    private static NegocioException invalido(String titulo, String mensaje) {
        return new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, titulo, mensaje);
    }

    private Establecimiento establecimiento(UsuarioRequest req) {
        if (req.establecimientoId() == null) {
            if (req.rol() == Rol.ADMIN) return null;
            throw invalido("Datos incompletos", "Seleccione el establecimiento del usuario.");
        }
        return establecimientos.findById(req.establecimientoId())
                .orElseThrow(() -> NegocioException.noEncontrado("El establecimiento"));
    }

    private void validarUsername(String username, Integer idExcluido) {
        usuarios.findByUsernameIgnoreCase(username.trim()).filter(o -> !o.getId().equals(idExcluido)).ifPresent(o -> {
            throw new NegocioException(HttpStatus.CONFLICT, "Usuario ocupado",
                    "Ya existe el usuario «" + o.getUsername() + "». Elija otro nombre de usuario.");
        });
    }

    private static void validarPassword(String password) {
        if (password.length() < MIN_PASSWORD) {
            throw invalido("Contraseña muy corta", "La contraseña debe tener al menos " + MIN_PASSWORD + " caracteres.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES_PASSWORD) {
            throw invalido("Contraseña muy larga", "La contraseña no debe superar " + MAX_BYTES_PASSWORD + " caracteres.");
        }
    }
}
