package pe.redsaludhuamanga.gestionpersonal.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import pe.redsaludhuamanga.gestionpersonal.domain.Rol;
import pe.redsaludhuamanga.gestionpersonal.service.NegocioException;

/**
 * Exige el encabezado "Authorization: Bearer &lt;token&gt;" en todas las rutas /api salvo el login,
 * y el rol de administrador en las marcadas con {@link SoloAdmin}.
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String ATRIBUTO_SESION = "sesion";

    private final AuthService auth;

    public AuthInterceptor(AuthService auth) {
        this.auth = auth;
    }

    public static String token(HttpServletRequest req) {
        String h = req.getHeader("Authorization");
        return h != null && h.startsWith("Bearer ") ? h.substring(7) : null;
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) {
            return true;
        }
        AuthService.Sesion sesion = auth.validar(token(req)).orElseThrow(() ->
                new NegocioException(HttpStatus.UNAUTHORIZED, "Sesión expirada",
                        "Su sesión ha expirado. Inicie sesión nuevamente."));
        if (sesion.rol() != Rol.ADMIN && handler instanceof HandlerMethod m
                && (m.hasMethodAnnotation(SoloAdmin.class) || m.getBeanType().isAnnotationPresent(SoloAdmin.class))) {
            throw new NegocioException(HttpStatus.FORBIDDEN, "Sin acceso",
                    "Solo un usuario administrador puede realizar esta operación.");
        }
        req.setAttribute(ATRIBUTO_SESION, sesion);
        return true;
    }
}
