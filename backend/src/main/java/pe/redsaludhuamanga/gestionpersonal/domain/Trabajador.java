package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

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
    private boolean activo = true;

    @Column(name = "fecha_inicio")
    private LocalDate fechaInicio;

    @Column(name = "fecha_fin")
    private LocalDate fechaFin;

    /** Periodos terminados antes del actual, del más reciente al más antiguo. */
    @OneToMany(mappedBy = "trabajador", cascade = CascadeType.ALL)
    @OrderBy("fechaFin DESC")
    private List<PeriodoLaboral> periodosAnteriores = new ArrayList<>();

    /** Fechas de un periodo de labores. inicio null = no se conoce; fin null = sigue laborando. */
    public record Tramo(LocalDate inicio, LocalDate fin) {
        public boolean incluye(LocalDate desde, LocalDate hasta) {
            return (inicio == null || !desde.isBefore(inicio)) && (fin == null || !hasta.isAfter(fin));
        }
    }

    /** Trabajador nuevo, activo y sin datos todavía. */
    public Trabajador() {
    }

    public void actualizarPersonales(TipoDocumento tipoDocumento, String dni, String apellidoPaterno, String apellidoMaterno,
                                     String nombres, Genero genero, Profesion profesion) {
        this.tipoDocumento = tipoDocumento;
        this.dni = dni;
        this.apellidoPaterno = apellidoPaterno;
        this.apellidoMaterno = apellidoMaterno;
        this.nombres = nombres;
        this.genero = genero;
        this.profesion = profesion;
    }

    public void actualizarLaborales(Cargo cargo, CondicionLaboral condicionLaboral, Establecimiento establecimiento,
                                    String regimenLaboral, LocalDate fechaInicio, LocalDate fechaFin) {
        this.cargo = cargo;
        this.condicionLaboral = condicionLaboral;
        this.establecimiento = establecimiento;
        this.regimenLaboral = regimenLaboral;
        this.fechaInicio = fechaInicio;
        this.fechaFin = fechaFin;
    }

    /** Guarda el periodo que terminó y lo deja activo, listo para recibir los datos laborales del nuevo. */
    public void cerrarPeriodo(LocalDate finAnterior) {
        periodosAnteriores.addFirst(new PeriodoLaboral(this, finAnterior));
        this.activo = true;
    }

    /** Todos los periodos de labores, del más reciente al más antiguo. */
    public List<Tramo> getTramos() {
        List<Tramo> l = new ArrayList<>();
        l.add(new Tramo(fechaInicio, fechaFin));
        periodosAnteriores.forEach(p -> l.add(new Tramo(p.getFechaInicio(), p.getFechaFin())));
        return l;
    }

    public List<PeriodoLaboral> getPeriodosAnteriores() { return periodosAnteriores; }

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
    public void setActivo(boolean activo) { this.activo = activo; }
    /** Inicio de labores; null si no se conoce. */
    public LocalDate getFechaInicio() { return fechaInicio; }
    /** Fin de labores; null si sigue laborando. */
    public LocalDate getFechaFin() { return fechaFin; }

    /** Apellido paterno y materno juntos. */
    public String getApellidos() {
        return apellidoMaterno == null ? apellidoPaterno : apellidoPaterno + " " + apellidoMaterno;
    }

    /** "QUISPE HUAMÁN, María Elena" */
    public String getNombreCompleto() {
        return getApellidos() + ", " + nombres;
    }
}
