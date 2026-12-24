package pe.redsaludhuamanga.gestionpersonal.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.redsaludhuamanga.gestionpersonal.auth.AuthInterceptor;
import pe.redsaludhuamanga.gestionpersonal.auth.AuthService;
import pe.redsaludhuamanga.gestionpersonal.auth.SoloAdmin;
import pe.redsaludhuamanga.gestionpersonal.service.TrabajadorService;
import pe.redsaludhuamanga.gestionpersonal.service.UsuarioService;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.*;

import java.util.List;

/** Gestión de usuarios: solo para administradores. */
@RestController
@RequestMapping("/api")
@SoloAdmin
public class UsuarioController {

    private final UsuarioService usuarios;
    private final TrabajadorService trabajadores;

    public UsuarioController(UsuarioService usuarios, TrabajadorService trabajadores) {
        this.usuarios = usuarios;
        this.trabajadores = trabajadores;
    }

    @GetMapping("/usuarios")
    public List<UsuarioDto> listar() {
        return usuarios.listar();
    }

    /** Trabajadores para crear su usuario, por documento, apellidos y nombres o establecimiento. */
    @GetMapping("/usuarios/trabajadores")
    public List<TrabajadorDto> buscarTrabajadores(@RequestParam String q) {
        return trabajadores.buscarConEstablecimiento(q);
    }

    /** Nombre, usuario libre y establecimiento propuestos para un trabajador. */
    @GetMapping("/usuarios/sugerencia")
    public SugerenciaUsuarioDto sugerir(@RequestParam Integer trabajadorId) {
        return usuarios.sugerir(trabajadorId);
    }

    @GetMapping("/establecimientos")
    public List<EstablecimientoDto> establecimientos() {
        return usuarios.establecimientos();
    }

    @PostMapping("/usuarios")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioDto crear(@Valid @RequestBody UsuarioRequest req) {
        return usuarios.crear(req);
    }

    @PutMapping("/usuarios/{id}")
    public UsuarioDto actualizar(@PathVariable Integer id, @Valid @RequestBody UsuarioRequest req, HttpServletRequest http,
                                 @RequestAttribute(AuthInterceptor.ATRIBUTO_SESION) AuthService.Sesion sesion) {
        return usuarios.actualizar(id, req, sesion.usuarioId(), AuthInterceptor.token(http));
    }

    @DeleteMapping("/usuarios/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Integer id,
                         @RequestAttribute(AuthInterceptor.ATRIBUTO_SESION) AuthService.Sesion sesion) {
        usuarios.eliminar(id, sesion.usuarioId());
    }
}
