package pe.redsaludhuamanga.gestionpersonal.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.redsaludhuamanga.gestionpersonal.auth.SoloAdmin;
import pe.redsaludhuamanga.gestionpersonal.service.DatosTrabajadorService;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.CatalogosDto;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.ReingresoRequest;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.TrabajadorDatos;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.TrabajadorDto;

/** Alta y edición de trabajadores: solo para administradores. */
@RestController
@RequestMapping("/api/trabajadores")
@SoloAdmin
public class TrabajadorController {

    private final DatosTrabajadorService datos;

    public TrabajadorController(DatosTrabajadorService datos) {
        this.datos = datos;
    }

    /** Opciones de las listas del formulario. */
    @GetMapping("/catalogos")
    public CatalogosDto catalogos() {
        return datos.catalogos();
    }

    @GetMapping("/{id}/datos")
    public TrabajadorDatos obtener(@PathVariable Integer id) {
        return datos.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TrabajadorDto crear(@Valid @RequestBody TrabajadorDatos req) {
        return datos.crear(req);
    }

    @PutMapping("/{id}")
    public TrabajadorDto actualizar(@PathVariable Integer id, @Valid @RequestBody TrabajadorDatos req) {
        return datos.actualizar(id, req);
    }

    /** Empieza un periodo de labores nuevo, que puede ser en otro establecimiento, y conserva el anterior. */
    @PostMapping("/{id}/reingreso")
    public TrabajadorDto reingresar(@PathVariable Integer id, @Valid @RequestBody ReingresoRequest req) {
        return datos.reingresar(id, req);
    }
}
