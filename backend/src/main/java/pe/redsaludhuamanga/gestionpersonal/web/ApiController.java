package pe.redsaludhuamanga.gestionpersonal.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.redsaludhuamanga.gestionpersonal.auth.AuthInterceptor;
import pe.redsaludhuamanga.gestionpersonal.auth.AuthService;
import pe.redsaludhuamanga.gestionpersonal.repository.TipoRegistroRepository;
import pe.redsaludhuamanga.gestionpersonal.service.RegistroService;
import pe.redsaludhuamanga.gestionpersonal.service.TrabajadorService;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.*;

import java.time.LocalDate;
import java.util.List;

/** API REST consumida por el frontend Angular. */
@RestController
@RequestMapping("/api")
public class ApiController {

    private final AuthService auth;
    private final TrabajadorService trabajadores;
    private final RegistroService registros;
    private final TipoRegistroRepository tipos;

    public ApiController(AuthService auth, TrabajadorService trabajadores, RegistroService registros,
                         TipoRegistroRepository tipos) {
        this.auth = auth;
        this.trabajadores = trabajadores;
        this.registros = registros;
        this.tipos = tipos;
    }

    // ---------- Autenticación ----------
    @PostMapping("/auth/login")
    public SesionResponse login(@Valid @RequestBody LoginRequest req) {
        return auth.login(req.username(), req.password());
    }

    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest req) {
        auth.logout(AuthInterceptor.token(req));
    }

    // ---------- Catálogos ----------
    @GetMapping("/tipos-registro")
    public List<TipoRegistroDto> tipos() {
        return tipos.findAllByOrderByOrdenAsc().stream().map(TipoRegistroDto::de).toList();
    }

    // ---------- Trabajadores ----------
    @GetMapping("/trabajadores")
    public List<TrabajadorDto> buscar(@RequestParam String q) {
        return trabajadores.buscar(q);
    }

    @GetMapping("/trabajadores/{id}")
    public TrabajadorDto trabajador(@PathVariable Integer id) {
        return trabajadores.obtener(id);
    }

    @GetMapping("/trabajadores/{id}/resumen")
    public ResumenDto resumen(@PathVariable Integer id, @RequestParam int anio, @RequestParam int mes) {
        return trabajadores.resumen(id, anio, mes);
    }

    @GetMapping("/trabajadores/{id}/vacaciones")
    public List<PeriodoVacacionesDto> vacaciones(@PathVariable Integer id, @RequestParam int anio) {
        return trabajadores.vacacionesPorPeriodo(id, anio);
    }

    @GetMapping("/trabajadores/{id}/registros")
    public List<RegistroDto> registros(@PathVariable Integer id,
                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                                       @RequestParam(required = false) Integer tipoId) {
        return registros.listar(id, desde, hasta, tipoId);
    }

    @PostMapping("/trabajadores/{id}/registros")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistroDto crear(@PathVariable Integer id, @Valid @RequestBody RegistroRequest req,
                             @RequestAttribute(AuthInterceptor.ATRIBUTO_SESION) AuthService.Sesion sesion) {
        return registros.crear(id, req, sesion.usuarioId());
    }

    // ---------- Registros ----------
    @GetMapping("/registros/{id}")
    public RegistroDto registro(@PathVariable Integer id) {
        return registros.obtener(id);
    }

    @PutMapping("/registros/{id}")
    public RegistroDto actualizar(@PathVariable Integer id, @Valid @RequestBody RegistroRequest req) {
        return registros.actualizar(id, req);
    }

    @DeleteMapping("/registros/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Integer id) {
        registros.eliminar(id);
    }
}
