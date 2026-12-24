package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;
import java.time.LocalDate;

/** Feriado que se repite cada año en el mismo día y mes; sirve de plantilla (tabla feriado_fijo). */
@Entity
@Table(name = "feriado_fijo")
public class FeriadoFijo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private short mes;

    @Column(nullable = false)
    private short dia;

    @Column(nullable = false, length = 100)
    private String nombre;

    protected FeriadoFijo() {
    }

    public FeriadoFijo(int mes, int dia, String nombre) {
        actualizar(mes, dia, nombre);
    }

    public final void actualizar(int mes, int dia, String nombre) {
        this.mes = (short) mes;
        this.dia = (short) dia;
        this.nombre = nombre;
    }

    public LocalDate enAnio(int anio) {
        return LocalDate.of(anio, mes, dia);
    }

    public Integer getId() { return id; }
    public int getMes() { return mes; }
    public int getDia() { return dia; }
    public String getNombre() { return nombre; }
}
