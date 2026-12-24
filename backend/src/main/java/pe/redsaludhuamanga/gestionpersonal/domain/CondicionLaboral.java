package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;

/** Condición laboral: nombrado, contratado, destacado… (tabla condicion_laboral). */
@Entity
@Table(name = "condicion_laboral")
public class CondicionLaboral extends Catalogo {

    protected CondicionLaboral() {
    }
}
