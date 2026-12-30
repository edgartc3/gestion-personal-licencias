package pe.redsaludhuamanga.gestionpersonal.auth;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import pe.redsaludhuamanga.gestionpersonal.domain.Rol;
import pe.redsaludhuamanga.gestionpersonal.domain.Trabajador;
import pe.redsaludhuamanga.gestionpersonal.service.NegocioException;

/**
 * Trabajadores sobre los que puede operar el usuario de la petición actual.
 * Todo acceso a un trabajador o a sus registros debe pasar por aquí.
 */
@Component
public class Alcance {

    /** Id del único establecimiento permitido, o null si puede ver todos. */
    public Integer establecimientoId() {
        AuthService.Sesion sesion = sesion();
        return sesion.todos() ? null : sesion.establecimientoId();
    }

    public boolean esAdmin() {
        return sesion().rol() == Rol.ADMIN;
    }

    private static AuthService.Sesion sesion() {
        Object s = RequestContextHolder.currentRequestAttributes()
                .getAttribute(AuthInterceptor.ATRIBUTO_SESION, RequestAttributes.SCOPE_REQUEST);
        if (!(s instanceof AuthService.Sesion sesion)) {
            throw new IllegalStateException("No hay una sesión en la petición actual");
        }
        return sesion;
    }

    public Trabajador verificar(Trabajador t) {
        Integer permitido = establecimientoId();
        if (permitido != null && !permitido.equals(t.getEstablecimiento().getId())) {
            throw new NegocioException(HttpStatus.FORBIDDEN, "Sin acceso",
                    "El trabajador no pertenece a su establecimiento.");
        }
        return t;
    }
}
