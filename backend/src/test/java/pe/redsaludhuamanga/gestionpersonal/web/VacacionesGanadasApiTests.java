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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Permisos y validación al registrar vacaciones ganadas. Usa la base local; cada prueba se revierte al terminar. */
@SpringBootTest
@Transactional
class VacacionesGanadasApiTests {

    @Autowired WebApplicationContext contexto;
    @Autowired EntityManager em;
    @MockitoBean AuthService auth;

    private MockMvc mvc;
    private String ruta;

    @BeforeEach
    void datos() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).build();
        Object id = em.createNativeQuery("""
                SELECT TOP 1 t.id FROM trabajador t WHERE NOT EXISTS (SELECT 1 FROM vacacion v WHERE v.trabajador_id = t.id)
                AND t.fecha_inicio < '2025-01-01' AND t.activo = 1
                ORDER BY t.id""").getSingleResult();
        ruta = "/api/trabajadores/" + id + "/vacaciones";
    }

    private void entrar(Rol rol) {
        AuthService.Sesion s = mock(AuthService.Sesion.class);
        when(s.rol()).thenReturn(rol);
        when(s.todos()).thenReturn(true);
        when(s.usuarioId()).thenReturn((Integer) em.createNativeQuery("SELECT MIN(id) FROM usuario").getSingleResult());
        when(auth.validar(any())).thenReturn(Optional.of(s));
    }

    private ResultActions registrar(String vacaciones) throws Exception {
        return mvc.perform(post(ruta).contentType(MediaType.APPLICATION_JSON).content("{\"vacaciones\":" + vacaciones + "}"));
    }

    @Test
    void elUsuarioNormalVeLosAniosPeroNoRegistra() throws Exception {
        entrar(Rol.NORMAL);
        mvc.perform(get(ruta + "/faltantes")).andExpect(status().isOk()).andExpect(jsonPath("$[0]").value(2024));
        registrar("[{\"anio\":2024,\"dias\":30}]").andExpect(status().isForbidden());
        mvc.perform(get(ruta + "/estimados")).andExpect(status().isForbidden());
        corregir("{\"anio\":2024,\"dias\":20}").andExpect(status().isForbidden());
        mvc.perform(get(ruta + "/faltantes")).andExpect(jsonPath("$[0]").value(2024));
    }

    @Test
    void elAdministradorRegistraConDatosValidos() throws Exception {
        entrar(Rol.ADMIN);
        mvc.perform(get(ruta + "/estimados")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].anio").value(2024)).andExpect(jsonPath("$[0].estimado").isNumber());
        for (String malo : new String[]{"[]", "[null]", "[{\"anio\":2024}]", "[{\"anio\":2024,\"dias\":0}]", "[{\"anio\":2024,\"dias\":61}]", "[{\"dias\":30}]"}) {
            registrar(malo).andExpect(status().isBadRequest());
        }
        registrar("[{\"anio\":2024,\"dias\":30}]").andExpect(status().isCreated()).andExpect(jsonPath("$[0]").value(2025));
        registrar("[{\"anio\":2024,\"dias\":30}]").andExpect(status().isConflict());
        corregir("{\"anio\":2024,\"dias\":0}").andExpect(status().isBadRequest());
        corregir("{\"anio\":2025,\"dias\":20}").andExpect(status().isConflict()); // aún no registradas
        corregir("{\"anio\":2024,\"dias\":20}").andExpect(status().isNoContent());
        em.flush();
        em.clear(); // la fecha de registro la pone la base
        mvc.perform(get(ruta)).andExpect(jsonPath("$[0].dias").value(20));
        mvc.perform(get(ruta + "/estimados?anio=2024")).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].anio").value(2024));
    }

    private ResultActions corregir(String vacacion) throws Exception {
        return mvc.perform(put(ruta).contentType(MediaType.APPLICATION_JSON).content(vacacion));
    }
}
