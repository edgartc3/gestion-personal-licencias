package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;
import java.time.LocalDate;

/** Periodo de labores ya terminado de un trabajador que reingresó (tabla periodo_laboral). */
@Entity
@Table(name = "periodo_laboral")
public class PeriodoLaboral {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trabajador_id", nullable = false)
    private Trabajador trabajador;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "establecimiento_id", nullable = false)
    private Establecimiento establecimiento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cargo_id", nullable = false)
    private Cargo cargo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "condicion_laboral_id", nullable = false)
    private CondicionLaboral condicionLaboral;

    @Column(name = "regimen_laboral", nullable = false, length = 30)
    private String regimenLaboral;

    @Column(name = "fecha_inicio")
    private LocalDate fechaInicio;

    @Column(name = "fecha_fin", nullable = false)
    private LocalDate fechaFin;

    protected PeriodoLaboral() {
    }

    /** Copia los datos laborales actuales del trabajador. */
    PeriodoLaboral(Trabajador t, LocalDate fechaFin) {
        this.trabajador = t;
        this.establecimiento = t.getEstablecimiento();
        this.cargo = t.getCargo();
        this.condicionLaboral = t.getCondicionLaboral();
        this.regimenLaboral = t.getRegimenLaboral();
        this.fechaInicio = t.getFechaInicio();
        this.fechaFin = fechaFin;
    }

    public Trabajador getTrabajador() { return trabajador; }
    public Establecimiento getEstablecimiento() { return establecimiento; }
    public Cargo getCargo() { return cargo; }
    public String getRegimenLaboral() { return regimenLaboral; }
    /** null si no se conoce. */
    public LocalDate getFechaInicio() { return fechaInicio; }
    public LocalDate getFechaFin() { return fechaFin; }
}
