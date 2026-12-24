package pe.redsaludhuamanga.gestionpersonal.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.redsaludhuamanga.gestionpersonal.auth.AuthInterceptor;
import pe.redsaludhuamanga.gestionpersonal.auth.AuthService;
import pe.redsaludhuamanga.gestionpersonal.auth.SoloAdmin;
import pe.redsaludhuamanga.gestionpersonal.service.FeriadoService;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.*;

import java.util.List;

/**
 * Gestión de feriados: plantilla de feriados fijos y feriados de cada año. Solo para administradores,
 * salvo la consulta de un año, que usa el calendario de todos los usuarios.
 */
@RestController
@RequestMapping("/api")
public class FeriadoController {

    private final FeriadoService feriados;

    public FeriadoController(FeriadoService feriados) {
        this.feriados = feriados;
    }

    // ---------- Plantilla ----------
    @GetMapping("/feriados-fijos")
    @SoloAdmin
    public List<FeriadoFijoDto> fijos() {
        return feriados.listarFijos();
    }

    @PostMapping("/feriados-fijos")
    @SoloAdmin
    @ResponseStatus(HttpStatus.CREATED)
    public FeriadoFijoDto crearFijo(@Valid @RequestBody FeriadoFijoRequest req) {
        return feriados.crearFijo(req);
    }

    @PutMapping("/feriados-fijos/{id}")
    @SoloAdmin
    public FeriadoFijoDto actualizarFijo(@PathVariable Integer id, @Valid @RequestBody FeriadoFijoRequest req) {
        return feriados.actualizarFijo(id, req);
    }

    @DeleteMapping("/feriados-fijos/{id}")
    @SoloAdmin
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarFijo(@PathVariable Integer id) {
        feriados.eliminarFijo(id);
    }

    // ---------- Feriados de un año ----------
    /** Abierta a todos los usuarios: el calendario resalta los feriados. */
    @GetMapping("/feriados")
    public List<FeriadoDto> listar(@RequestParam int anio) {
        return feriados.listar(anio);
    }

    @PostMapping("/feriados/generar")
    @SoloAdmin
    public GeneracionFeriadosDto generar(@RequestParam int anio,
                                         @RequestAttribute(AuthInterceptor.ATRIBUTO_SESION) AuthService.Sesion sesion) {
        return feriados.generar(anio, sesion.usuarioId());
    }

    @PostMapping("/feriados")
    @SoloAdmin
    @ResponseStatus(HttpStatus.CREATED)
    public FeriadoDto crear(@Valid @RequestBody FeriadoRequest req,
                            @RequestAttribute(AuthInterceptor.ATRIBUTO_SESION) AuthService.Sesion sesion) {
        return feriados.crear(req, sesion.usuarioId());
    }

    @PutMapping("/feriados/{id}")
    @SoloAdmin
    public FeriadoDto actualizar(@PathVariable Integer id, @Valid @RequestBody FeriadoRequest req) {
        return feriados.actualizar(id, req);
    }

    @DeleteMapping("/feriados/{id}")
    @SoloAdmin
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Integer id) {
        feriados.eliminar(id);
    }
}
