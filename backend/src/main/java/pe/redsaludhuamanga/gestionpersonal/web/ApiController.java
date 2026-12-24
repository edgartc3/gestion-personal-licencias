package pe.redsaludhuamanga.gestionpersonal.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.apache.commons.lang3.StringUtils;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pe.redsaludhuamanga.gestionpersonal.auth.AuthInterceptor;
import pe.redsaludhuamanga.gestionpersonal.auth.AuthService;
import pe.redsaludhuamanga.gestionpersonal.repository.TipoRegistroRepository;
import pe.redsaludhuamanga.gestionpersonal.service.KardexService;
import pe.redsaludhuamanga.gestionpersonal.service.RegistroService;
import pe.redsaludhuamanga.gestionpersonal.service.ReporteService;
import pe.redsaludhuamanga.gestionpersonal.service.TrabajadorService;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.*;

import java.nio.charset.StandardCharsets;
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
    private final ReporteService reportes;
    private final KardexService kardex;

    public ApiController(AuthService auth, TrabajadorService trabajadores, RegistroService registros,
                         TipoRegistroRepository tipos, ReporteService reportes, KardexService kardex) {
        this.auth = auth;
        this.trabajadores = trabajadores;
        this.registros = registros;
        this.tipos = tipos;
        this.reportes = reportes;
        this.kardex = kardex;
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
    public List<VacacionPendienteDto> vacaciones(@PathVariable Integer id) {
        return trabajadores.pendientes(id, LocalDate.now().getYear());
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

    /**
     * Reporte PDF de vacaciones y licencias. Sin desde/hasta = todo el historial;
     * sin tipos = todos los tipos de registro.
     */
    @GetMapping("/trabajadores/{id}/reporte")
    public ResponseEntity<byte[]> reporte(@PathVariable Integer id,
                                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                                          @RequestParam(required = false) List<Integer> tipos,
                                          @RequestAttribute(AuthInterceptor.ATRIBUTO_SESION) AuthService.Sesion sesion) {
        TrabajadorDto t = trabajadores.obtener(id);
        byte[] pdf = reportes.generar(id, desde, hasta, tipos, sesion.nombre());
        String sufijo = desde == null && hasta == null ? "historial"
                : (desde != null ? desde : "inicio") + "_" + (hasta != null ? hasta : "fin");
        String fullName = StringUtils.stripAccents(t.nombreCompleto());
        String cleanFullName = StringUtils.replacePattern(fullName, "[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ\\s]", "");
        String outFileName = StringUtils.EMPTY
                .concat(cleanFullName.replace(" ","_"))
                .concat("_")
                .concat(t.dni())
                .concat("_")
                .concat(sufijo)
                .concat(".pdf");
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(outFileName).build().toString())
                .body(pdf);
    }

    // ---------- Reportes generales ----------
    /** Kardex de asistencia de todo el personal en Excel: una hoja por cada mes elegido del año. */
    @GetMapping("/reportes/kardex")
    public ResponseEntity<byte[]> kardex(@RequestParam int anio, @RequestParam List<Integer> meses) {
        byte[] xlsx = kardex.generar(anio, meses);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(KardexService.nombreArchivo(anio, meses), StandardCharsets.UTF_8).build().toString())
                .body(xlsx);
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
