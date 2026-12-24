package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;

/** Género del trabajador (tabla genero). */
@Entity
@Table(name = "genero")
public class Genero extends Catalogo {

    protected Genero() {
    }
}
