package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;

/** Profesión del trabajador (tabla profesion). */
@Entity
@Table(name = "profesion")
public class Profesion extends Catalogo {

    protected Profesion() {
    }
}
