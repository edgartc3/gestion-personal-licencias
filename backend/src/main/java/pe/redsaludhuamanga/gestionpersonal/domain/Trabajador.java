package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "trabajador")
public class Trabajador {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 8, columnDefinition = "char(8)")
    private String dni;

    @Column(nullable = false, length = 100)
    private String apellidos;

    @Column(nullable = false, length = 100)
    private String nombres;

    @Column(nullable = false, length = 120)
    private String cargo;

    @Column(nullable = false, length = 120)
    private String establecimiento;

    @Column(name = "regimen_laboral", nullable = false, length = 30)
    private String regimenLaboral;

    @Column(name = "dias_vacaciones", nullable = false)
    private int diasVacaciones;

    @Column(nullable = false)
    private boolean activo;

    protected Trabajador() {
    }

    public Integer getId() { return id; }
    public String getDni() { return dni; }
    public String getApellidos() { return apellidos; }
    public String getNombres() { return nombres; }
    public String getCargo() { return cargo; }
    public String getEstablecimiento() { return establecimiento; }
    public String getRegimenLaboral() { return regimenLaboral; }
    public int getDiasVacaciones() { return diasVacaciones; }
    public boolean isActivo() { return activo; }

    /** "QUISPE HUAMÁN, María Elena" */
    public String getNombreCompleto() {
        return apellidos + ", " + nombres;
    }
}
