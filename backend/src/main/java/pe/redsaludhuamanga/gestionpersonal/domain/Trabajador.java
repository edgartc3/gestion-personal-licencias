package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "trabajador")
public class Trabajador {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    /** Número de documento: DNI o carnet de extranjería (ver tipoDocumento). */
    @Column(nullable = false, length = 12)
    private String dni;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tipo_documento_id", nullable = false)
    private TipoDocumento tipoDocumento;

    @Column(name = "apellido_paterno", nullable = false, length = 60)
    private String apellidoPaterno;

    @Column(name = "apellido_materno", length = 60)
    private String apellidoMaterno;

    @Column(nullable = false, length = 100)
    private String nombres;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "genero_id", nullable = false)
    private Genero genero;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "profesion_id")
    private Profesion profesion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cargo_id", nullable = false)
    private Cargo cargo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "condicion_laboral_id", nullable = false)
    private CondicionLaboral condicionLaboral;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "establecimiento_id", nullable = false)
    private Establecimiento establecimiento;

    @Column(name = "regimen_laboral", nullable = false, length = 30)
    private String regimenLaboral;

    @Column(nullable = false)
    private boolean activo;

    protected Trabajador() {
    }

    public Integer getId() { return id; }
    public String getDni() { return dni; }
    public TipoDocumento getTipoDocumento() { return tipoDocumento; }
    public String getApellidoPaterno() { return apellidoPaterno; }
    public String getApellidoMaterno() { return apellidoMaterno; }
    public String getNombres() { return nombres; }
    public Genero getGenero() { return genero; }
    /** null si el Excel no la indica. */
    public Profesion getProfesion() { return profesion; }
    public Cargo getCargo() { return cargo; }
    public CondicionLaboral getCondicionLaboral() { return condicionLaboral; }
    public Establecimiento getEstablecimiento() { return establecimiento; }
    public String getRegimenLaboral() { return regimenLaboral; }
    public boolean isActivo() { return activo; }

    /** Apellido paterno y materno juntos. */
    public String getApellidos() {
        return apellidoMaterno == null ? apellidoPaterno : apellidoPaterno + " " + apellidoMaterno;
    }

    /** "QUISPE HUAMÁN, María Elena" */
    public String getNombreCompleto() {
        return getApellidos() + ", " + nombres;
    }
}
