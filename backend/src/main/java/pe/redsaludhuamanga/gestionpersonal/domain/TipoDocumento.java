package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;

/** Tipo de documento de identidad: DNI, carnet de extranjería (tabla tipo_documento). */
@Entity
@Table(name = "tipo_documento")
public class TipoDocumento extends Catalogo {

    protected TipoDocumento() {
    }
}
