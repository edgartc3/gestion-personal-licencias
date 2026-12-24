package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;

/** Días que un registro de vacaciones descuenta de las vacaciones ganadas de un año (tabla vacacion_uso). */
@Entity
@Table(name = "vacacion_uso")
public class VacacionUso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registro_id", nullable = false)
    private Registro registro;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vacacion_id", nullable = false)
    private VacacionGanada vacacion;

    @Column(nullable = false)
    private int dias;

    protected VacacionUso() {
    }

    VacacionUso(Registro registro, VacacionGanada vacacion, int dias) {
        this.registro = registro;
        actualizar(vacacion, dias);
    }

    void actualizar(VacacionGanada vacacion, int dias) {
        this.vacacion = vacacion;
        this.dias = dias;
    }

    public Integer getId() { return id; }
    public Registro getRegistro() { return registro; }
    public VacacionGanada getVacacion() { return vacacion; }
    public int getDias() { return dias; }
}
