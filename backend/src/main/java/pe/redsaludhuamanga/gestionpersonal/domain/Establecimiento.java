package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;

/** Establecimiento de salud (tabla establecimiento). */
@Entity
@Table(name = "establecimiento")
public class Establecimiento extends Catalogo {

    @Column(name = "codigo_renaes", nullable = false, length = 10)
    private String codigoRenaes;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "distrito_id", nullable = false)
    private Distrito distrito;

    protected Establecimiento() {
    }

    public String getCodigoRenaes() { return codigoRenaes; }
    public Distrito getDistrito() { return distrito; }
}
