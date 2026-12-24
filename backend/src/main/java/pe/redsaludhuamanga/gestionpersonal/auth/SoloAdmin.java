package pe.redsaludhuamanga.gestionpersonal.auth;

import java.lang.annotation.*;

/** Rutas que solo puede usar un usuario administrador (lo exige {@link AuthInterceptor}). */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface SoloAdmin {
}
