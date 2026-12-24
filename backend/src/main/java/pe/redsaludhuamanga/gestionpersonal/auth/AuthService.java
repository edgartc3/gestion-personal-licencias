package pe.redsaludhuamanga.gestionpersonal.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import pe.redsaludhuamanga.gestionpersonal.domain.Establecimiento;
import pe.redsaludhuamanga.gestionpersonal.domain.Rol;
import pe.redsaludhuamanga.gestionpersonal.domain.Usuario;
import pe.redsaludhuamanga.gestionpersonal.repository.UsuarioRepository;
import pe.redsaludhuamanga.gestionpersonal.service.NegocioException;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.SesionResponse;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Inicio de sesión contra la tabla usuario (contraseñas BCrypt).
 * Las sesiones se guardan en memoria: al reiniciar el backend hay que volver a iniciar sesión.
 */
@Service
public class AuthService {

    /**
     * Usuario de una petición, con sus permisos vigentes.
     * todos: puede ver los trabajadores de todos los establecimientos.
     */
    public record Sesion(Integer usuarioId, String username, String nombre, Rol rol,
                         Integer establecimientoId, boolean todos) {
    }

    /** Lo que se guarda por token; los datos del usuario se leen de la base en cada petición. */
    private record Token(Integer usuarioId, Instant expira) {
    }

    private final UsuarioRepository usuarios;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Token> sesiones = new ConcurrentHashMap<>();
    private final Duration duracion;
    private final String sedeRenaes;

    public AuthService(UsuarioRepository usuarios, @Value("${app.sesion.horas:8}") long horas,
                       @Value("${app.sede.renaes}") String sedeRenaes) {
        this.usuarios = usuarios;
        this.duracion = Duration.ofHours(horas);
        this.sedeRenaes = sedeRenaes;
    }

    public SesionResponse login(String username, String password) {
        Usuario u = usuarios.findByUsernameIgnoreCase(username.trim())
                .filter(Usuario::isActivo)
                .filter(x -> encoder.matches(password, x.getPasswordHash()))
                .orElseThrow(() -> new NegocioException(HttpStatus.UNAUTHORIZED, "No se pudo iniciar sesión",
                        "El usuario o la contraseña son incorrectos. Verifique sus datos e intente nuevamente."));

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sesiones.put(token, new Token(u.getId(), Instant.now().plus(duracion)));
        String[] partes = u.getNombreCompleto().trim().split("\\s+");
        String iniciales = (Dtos.inicial(partes[0]) + (partes.length > 1 ? Dtos.inicial(partes[1]) : "")).toUpperCase();
        String establecimiento = u.getEstablecimiento() == null ? null : u.getEstablecimiento().getNombre();
        return new SesionResponse(token, u.getUsername(), u.getNombreCompleto(), establecimiento, iniciales, u.getRol(),
                veTodos(u) ? null : establecimiento);
    }

    /** Los administradores y los usuarios de la sede ven todos los establecimientos. */
    private boolean veTodos(Usuario u) {
        return u.getRol() == Rol.ADMIN || sedeRenaes.equals(u.getEstablecimiento().getCodigoRenaes());
    }

    /** Lee el usuario de la base: un cambio de rol o establecimiento, o su baja, vale desde la siguiente petición. */
    public Optional<Sesion> validar(String token) {
        if (token == null) {
            return Optional.empty();
        }
        Token s = sesiones.get(token);
        if (s == null || s.expira().isBefore(Instant.now())) {
            sesiones.remove(token);
            return Optional.empty();
        }
        return usuarios.findByIdAndActivoTrue(s.usuarioId()).map(u -> {
            Establecimiento e = u.getEstablecimiento();
            return new Sesion(u.getId(), u.getUsername(), u.getNombreCompleto(), u.getRol(),
                    e == null ? null : e.getId(), veTodos(u));
        });
    }

    public void logout(String token) {
        if (token != null) {
            sesiones.remove(token);
        }
    }

    /** Cierra las sesiones de un usuario (cambio de contraseña o baja), salvo la del token indicado. */
    public void cerrarSesiones(Integer usuarioId, String salvoToken) {
        sesiones.entrySet().removeIf(e -> e.getValue().usuarioId().equals(usuarioId) && !e.getKey().equals(salvoToken));
    }

    public String hash(String password) {
        return encoder.encode(password);
    }
}
