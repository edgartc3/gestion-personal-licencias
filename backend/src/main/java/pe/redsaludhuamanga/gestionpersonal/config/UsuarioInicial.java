package pe.redsaludhuamanga.gestionpersonal.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import pe.redsaludhuamanga.gestionpersonal.auth.AuthService;
import pe.redsaludhuamanga.gestionpersonal.domain.Rol;
import pe.redsaludhuamanga.gestionpersonal.domain.Usuario;
import pe.redsaludhuamanga.gestionpersonal.repository.UsuarioRepository;

/** Crea el primer usuario del sistema, administrador, si la tabla usuario está vacía. */
@Component
public class UsuarioInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(UsuarioInicial.class);

    private final UsuarioRepository usuarios;
    private final AuthService auth;
    private final String username;
    private final String password;
    private final String nombre;
    private final String area;

    public UsuarioInicial(UsuarioRepository usuarios, AuthService auth,
                          @Value("${app.usuario-inicial.username}") String username,
                          @Value("${app.usuario-inicial.password}") String password,
                          @Value("${app.usuario-inicial.nombre}") String nombre,
                          @Value("${app.usuario-inicial.area}") String area) {
        this.usuarios = usuarios;
        this.auth = auth;
        this.username = username;
        this.password = password;
        this.nombre = nombre;
        this.area = area;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (usuarios.count() == 0) {
            if (password == null || password.isBlank()) {
                log.warn("La tabla usuario está vacía y no se definió APP_PASSWORD_INICIAL: no se creó el usuario inicial.");
                return;
            }
            usuarios.save(new Usuario(username, auth.hash(password), nombre, area, Rol.ADMIN, null, true));
            log.info("Usuario inicial '{}' creado (ver app.usuario-inicial.* en application.properties).", username);
        }
    }
}
