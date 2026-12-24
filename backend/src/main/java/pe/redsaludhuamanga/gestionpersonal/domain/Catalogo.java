package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;

/** Base de los catálogos de personal: id y nombre. */
@MappedSuperclass
public abstract class Catalogo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 120)
    private String nombre;

    public Integer getId() { return id; }
    public String getNombre() { return nombre; }
}
