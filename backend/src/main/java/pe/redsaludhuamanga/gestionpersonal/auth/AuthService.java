package pe.redsaludhuamanga.gestionpersonal.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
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

    public record Sesion(Integer usuarioId, String username, String nombre, String area, Instant expira) {
    }

    private final UsuarioRepository usuarios;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Sesion> sesiones = new ConcurrentHashMap<>();
    private final Duration duracion;

    public AuthService(UsuarioRepository usuarios, @Value("${app.sesion.horas:8}") long horas) {
        this.usuarios = usuarios;
        this.duracion = Duration.ofHours(horas);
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
        sesiones.put(token, new Sesion(u.getId(), u.getUsername(), u.getNombreCompleto(), u.getArea(),
                Instant.now().plus(duracion)));
        String[] partes = u.getNombreCompleto().trim().split("\\s+");
        String iniciales = (Dtos.inicial(partes[0]) + (partes.length > 1 ? Dtos.inicial(partes[1]) : "")).toUpperCase();
        return new SesionResponse(token, u.getUsername(), u.getNombreCompleto(), u.getArea(), iniciales);
    }

    public Optional<Sesion> validar(String token) {
        if (token == null) {
            return Optional.empty();
        }
        Sesion s = sesiones.get(token);
        if (s == null || s.expira().isBefore(Instant.now())) {
            sesiones.remove(token);
            return Optional.empty();
        }
        return Optional.of(s);
    }

    public void logout(String token) {
        if (token != null) {
            sesiones.remove(token);
        }
    }

    public String hash(String password) {
        return encoder.encode(password);
    }
}
