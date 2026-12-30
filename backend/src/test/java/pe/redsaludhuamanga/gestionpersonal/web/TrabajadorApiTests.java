package pe.redsaludhuamanga.gestionpersonal.web;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import pe.redsaludhuamanga.gestionpersonal.auth.AuthService;
import pe.redsaludhuamanga.gestionpersonal.domain.Rol;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Alta y edición de trabajadores. Usa la base local; cada prueba se revierte al terminar. */
@SpringBootTest
@Transactional
class TrabajadorApiTests {

    private static final String RUTA = "/api/trabajadores";
    /** Documento de carnet que no existe en la base. */
    private static final String LIBRE = "ZZPRUEBA01";

    @Autowired WebApplicationContext contexto;
    @Autowired EntityManager em;
    @MockitoBean AuthService auth;

    private MockMvc mvc;

    @BeforeEach
    void datos() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).build();
    }

    private void entrar(Rol rol) {
        AuthService.Sesion s = mock(AuthService.Sesion.class);
        when(s.rol()).thenReturn(rol);
        when(s.todos()).thenReturn(true);
        when(s.usuarioId()).thenReturn((Integer) uno("SELECT MIN(id) FROM usuario"));
        when(auth.validar(any())).thenReturn(Optional.of(s));
    }

    private Object uno(String sql) {
        return em.createNativeQuery(sql).getSingleResult();
    }

    private String cuerpo(String tipo, String dni, String nombres, String inicio, String fin) {
        return """
                {"tipoDocumentoId":%s,"dni":"%s","apellidoPaterno":" prueba ","apellidoMaterno":"","nombres":"%s",
                 "generoId":%s,"profesionId":null,"cargoId":%s,"condicionLaboralId":%s,"establecimientoId":%s,
                 "regimenLaboral":"Regimen 276","fechaInicio":%s,"fechaFin":%s}""".formatted(
                uno("SELECT id FROM tipo_documento WHERE nombre " + ("DNI".equals(tipo) ? "=" : "<>") + " 'DNI'"), dni, nombres,
                uno("SELECT MIN(id) FROM genero"), uno("SELECT MIN(id) FROM cargo"), uno("SELECT MIN(id) FROM condicion_laboral"),
                uno("SELECT MIN(id) FROM establecimiento"), inicio == null ? "null" : '"' + inicio + '"', fin == null ? "null" : '"' + fin + '"');
    }

    private ResultActions crear(String cuerpo) throws Exception {
        return mvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private ResultActions editar(Object id, String cuerpo) throws Exception {
        return mvc.perform(put(RUTA + "/" + id).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    @Test
    void soloElAdministradorCreaYEdita() throws Exception {
        entrar(Rol.NORMAL);
        Object id = uno("SELECT MIN(id) FROM trabajador WHERE activo = 1");
        String c = cuerpo("CE", LIBRE, "ana", "2026-01-01", null);
        crear(c).andExpect(status().isForbidden());
        editar(id, c).andExpect(status().isForbidden());
        mvc.perform(get(RUTA + "/" + id + "/datos")).andExpect(status().isForbidden());
        mvc.perform(get(RUTA + "/catalogos")).andExpect(status().isForbidden());
        mvc.perform(get(RUTA + "/" + id)).andExpect(status().isOk()); // consultar sí puede
    }

    @Test
    void creaElTrabajadorYLoEncuentraEnLaBusqueda() throws Exception {
        entrar(Rol.ADMIN);
        mvc.perform(get(RUTA + "/catalogos")).andExpect(status().isOk())
                .andExpect(jsonPath("$.cargos[0].nombre").isString()).andExpect(jsonPath("$.regimenes.length()").value(2));
        crear(cuerpo("CE", LIBRE.toLowerCase(), "ana  maría ", "2026-03-01", null)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombreCompleto").value("PRUEBA, ANA MARÍA")).andExpect(jsonPath("$.dni").value(LIBRE));
        mvc.perform(get(RUTA).param("q", LIBRE)).andExpect(jsonPath("$.length()").value(1));
        crear(cuerpo("CE", LIBRE, "otra", "2026-03-01", null)).andExpect(status().isConflict());
    }

    @Test
    void rechazaDatosNoValidos() throws Exception {
        entrar(Rol.ADMIN);
        crear("{}").andExpect(status().isBadRequest());
        crear(cuerpo("DNI", "1234567", "ana", "2026-01-01", null)).andExpect(status().isUnprocessableContent());
        crear(cuerpo("CE", LIBRE, " ", "2026-01-01", null)).andExpect(status().isBadRequest());
        crear(cuerpo("CE", LIBRE, "ana", null, null)).andExpect(status().isUnprocessableContent());
        crear(cuerpo("CE", LIBRE, "ana", "2026-02-01", "2026-01-31")).andExpect(status().isUnprocessableContent());
        crear(cuerpo("CE", LIBRE, "ana", "2026-01-01", null).replace("Regimen 276", "Otro")).andExpect(status().isUnprocessableContent());
        crear(cuerpo("CE", LIBRE, "ana", "2026-01-01", null).replaceAll("\"cargoId\":\\d+", "\"cargoId\":-1")).andExpect(status().isNotFound());
    }

    @Test
    void elInactivoSoloLoEncuentraElAdministradorYSinDetalle() throws Exception {
        entrar(Rol.ADMIN);
        String c = cuerpo("CE", LIBRE, "ana", "2026-01-05", null);
        crear(c).andExpect(jsonPath("$.activo").value(true));
        Object id = uno("SELECT id FROM trabajador WHERE dni = '" + LIBRE + "'");
        em.createNativeQuery("INSERT INTO registro (trabajador_id, tipo_id, fecha_desde, fecha_hasta) VALUES (?1, 1, '2026-02-02', '2026-02-06')")
                .setParameter(1, id).executeUpdate();
        Object registro = uno("SELECT id FROM registro WHERE trabajador_id = " + id);
        String inactivo = c.replaceFirst("\\{", "{\"activo\":false,");
        editar(id, inactivo).andExpect(status().isOk()).andExpect(jsonPath("$.activo").value(false));

        String t = RUTA + "/" + id;
        for (String ruta : new String[]{t, t + "/resumen?anio=2026&mes=2", t + "/registros?desde=2026-01-01&hasta=2026-12-31",
                t + "/vacaciones", t + "/vacaciones/faltantes", t + "/reporte", "/api/registros/" + registro}) {
            mvc.perform(get(ruta)).andExpect(status().isForbidden()).andExpect(jsonPath("$.titulo").value("Trabajador inactivo"));
        }
        mvc.perform(delete("/api/registros/" + registro)).andExpect(status().isForbidden());
        mvc.perform(get(RUTA).param("q", LIBRE)).andExpect(jsonPath("$[0].activo").value(false));
        mvc.perform(get(t + "/datos")).andExpect(status().isOk()).andExpect(jsonPath("$.activo").value(false));
        entrar(Rol.NORMAL);
        mvc.perform(get(RUTA).param("q", LIBRE)).andExpect(jsonPath("$.length()").value(0));

        entrar(Rol.ADMIN);
        editar(id, inactivo.replace("\"activo\":false", "\"activo\":true")).andExpect(jsonPath("$.activo").value(true));
        mvc.perform(get(t)).andExpect(status().isOk());
    }

    @Test
    void reingresaEnOtroEstablecimientoYConservaElPeriodoAnterior() throws Exception {
        entrar(Rol.ADMIN);
        crear(cuerpo("CE", LIBRE, "ana", "2024-01-01", "2024-06-30")).andExpect(status().isCreated());
        Object id = uno("SELECT id FROM trabajador WHERE dni = '" + LIBRE + "'");
        String t = RUTA + "/" + id;
        em.createNativeQuery("INSERT INTO registro (trabajador_id, tipo_id, fecha_desde, fecha_hasta) VALUES (?1, 1, '2024-02-05', '2024-02-09')")
                .setParameter(1, id).executeUpdate();
        em.createNativeQuery("UPDATE trabajador SET activo = 0 WHERE id = ?1").setParameter(1, id).executeUpdate();
        em.clear();
        Object otro = uno("SELECT MAX(id) FROM establecimiento");
        String nombre = (String) uno("SELECT nombre FROM establecimiento WHERE id = " + otro);

        reingresar(t, "2024-02-08", "2026-07-01", otro).andExpect(status().isUnprocessableContent()); // corta una licencia
        reingresar(t, "2024-06-30", "2024-06-30", otro).andExpect(status().isUnprocessableContent());
        reingresar(t, "2023-12-31", "2026-07-01", otro).andExpect(status().isUnprocessableContent());
        entrar(Rol.NORMAL);
        reingresar(t, "2024-06-30", "2026-07-01", otro).andExpect(status().isForbidden());
        entrar(Rol.ADMIN);
        reingresar(t, "2024-06-30", "2026-07-01", otro).andExpect(status().isOk()).andExpect(jsonPath("$.activo").value(true));
        em.clear();

        mvc.perform(get(t)).andExpect(jsonPath("$.establecimiento").value(nombre)).andExpect(jsonPath("$.fechaInicio").value("2026-07-01"))
                .andExpect(jsonPath("$.fechaFin").isEmpty()).andExpect(jsonPath("$.periodosAnteriores.length()").value(1))
                .andExpect(jsonPath("$.periodosAnteriores[0].fechaInicio").value("2024-01-01"))
                .andExpect(jsonPath("$.periodosAnteriores[0].fechaFin").value("2024-06-30"));
        // 2025 no se laboró: no falta registrar sus vacaciones; el estimado solo cuenta el tiempo laborado
        mvc.perform(get(t + "/vacaciones/faltantes")).andExpect(jsonPath("$[0]").value(2024))
                .andExpect(jsonPath("$[?(@ == 2025)]").isEmpty());
        mvc.perform(get(t + "/vacaciones/estimados")).andExpect(jsonPath("$[0].estimado").value(15));
        mvc.perform(get(t + "/vacaciones/adelanto?desde=2026-10-01")).andExpect(jsonPath("$.estimado").value(7));
        // Se registra en ambos periodos, no entre ellos
        registrar(t, "2024-06-27", "2024-06-30").andExpect(status().isCreated());
        registrar(t, "2024-06-29", "2024-07-02").andExpect(status().isUnprocessableContent());
        registrar(t, "2025-03-03", "2025-03-04").andExpect(status().isUnprocessableContent());
        registrar(t, "2026-07-01", "2026-07-02").andExpect(status().isCreated());
        // El inicio del periodo actual no puede invadir el anterior
        editar(id, cuerpo("CE", LIBRE, "ana", "2024-06-30", null)).andExpect(status().isUnprocessableContent());
        editar(id, cuerpo("CE", LIBRE, "ana", "2026-06-15", null)).andExpect(status().isOk());
        editar(id, cuerpo("CE", LIBRE, "ana", "2026-07-02", null)).andExpect(status().isUnprocessableContent());
    }

    private ResultActions reingresar(String t, String fin, String inicio, Object establecimiento) throws Exception {
        return mvc.perform(post(t + "/reingreso").contentType(MediaType.APPLICATION_JSON).content("""
                {"finAnterior":"%s","fechaInicio":"%s","establecimientoId":%s,"cargoId":%s,"condicionLaboralId":%s,
                 "regimenLaboral":"Regimen 1057 (CAS)"}""".formatted(fin, inicio, establecimiento,
                uno("SELECT MAX(id) FROM cargo"), uno("SELECT MAX(id) FROM condicion_laboral"))));
    }

    private ResultActions registrar(String t, String desde, String hasta) throws Exception {
        return mvc.perform(post(t + "/registros").contentType(MediaType.APPLICATION_JSON).content(
                "{\"tipoId\":1,\"fechaDesde\":\"" + desde + "\",\"fechaHasta\":\"" + hasta + "\"}"));
    }

    @Test
    void editaSinDejarRegistrosFueraDelPeriodo() throws Exception {
        entrar(Rol.ADMIN);
        crear(cuerpo("CE", LIBRE, "ana", "2026-01-05", null)).andExpect(status().isCreated());
        Object id = uno("SELECT id FROM trabajador WHERE dni = '" + LIBRE + "'");
        em.createNativeQuery("INSERT INTO registro (trabajador_id, tipo_id, fecha_desde, fecha_hasta) VALUES (?1, 1, '2026-02-02', '2026-02-06')")
                .setParameter(1, id).executeUpdate();
        editar(id, cuerpo("CE", LIBRE, "ana", "2026-02-03", null)).andExpect(status().isUnprocessableContent());
        editar(id, cuerpo("CE", LIBRE, "ana", "2026-01-05", "2026-02-05")).andExpect(status().isUnprocessableContent());
        editar(id, cuerpo("CE", LIBRE, "ana", null, null)).andExpect(status().isUnprocessableContent());
        editar(id, cuerpo("DNI", String.valueOf(uno("SELECT MIN(dni) FROM trabajador WHERE LEN(dni) = 8")), "ana", "2026-01-05", null))
                .andExpect(status().isConflict());
        editar(id, cuerpo("CE", LIBRE + "2", "rosa", "2026-02-02", "2026-02-06")).andExpect(status().isOk())
                .andExpect(jsonPath("$.nombres").value("ROSA")).andExpect(jsonPath("$.fechaFin").value("2026-02-06"));
        mvc.perform(get(RUTA + "/" + id + "/datos")).andExpect(jsonPath("$.dni").value(LIBRE + "2"))
                .andExpect(jsonPath("$.apellidoMaterno").isEmpty()).andExpect(jsonPath("$.fechaInicio").value("2026-02-02"));
    }
}
