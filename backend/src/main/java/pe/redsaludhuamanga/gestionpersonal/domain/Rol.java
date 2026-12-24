package pe.redsaludhuamanga.gestionpersonal.domain;

/** Rol de un usuario del sistema (columna usuario.rol). */
public enum Rol {
    /** Gestiona los usuarios y los feriados, y opera sobre los trabajadores de todos los establecimientos. */
    ADMIN,
    /** Opera sobre los trabajadores de su establecimiento, o de todos si es el de la sede. */
    NORMAL
}
