package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;

/** Distrito donde está un establecimiento (tabla distrito). */
@Entity
@Table(name = "distrito")
public class Distrito extends Catalogo {

    @Column(nullable = false, length = 6, columnDefinition = "char(6)")
    private String ubigeo;

    @Column(nullable = false, length = 80)
    private String provincia;

    @Column(nullable = false, length = 80)
    private String departamento;

    protected Distrito() {
    }

    public String getUbigeo() { return ubigeo; }
    public String getProvincia() { return provincia; }
    public String getDepartamento() { return departamento; }
}
