package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;

/** Cargo del trabajador (tabla cargo). */
@Entity
@Table(name = "cargo")
public class Cargo extends Catalogo {

    /** Código de RR. HH., p. ej. CA168. */
    @Column(nullable = false, length = 10)
    private String codigo;

    protected Cargo() {
    }

    public String getCodigo() { return codigo; }
}
