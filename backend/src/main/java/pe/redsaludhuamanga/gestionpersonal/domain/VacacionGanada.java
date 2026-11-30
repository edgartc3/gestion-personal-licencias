package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Días de vacaciones ganados por un trabajador en un año (tabla vacacion_ganada). */
@Entity
@Table(name = "vacacion_ganada")
public class VacacionGanada {

    /** Valores de la columna estado. */
    public static final short INACTIVO = 0;
    public static final short ACTIVO = 1;
    public static final short USADO = 2;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trabajador_id", nullable = false)
    private Trabajador trabajador;

    @Column(nullable = false)
    private short anio;

    @Column(nullable = false)
    private int dias;

    @Column(nullable = false)
    private short estado;

    @Column(name = "periodo_desde", nullable = false)
    private LocalDate periodoDesde;

    @Column(name = "periodo_hasta", nullable = false)
    private LocalDate periodoHasta;

    @Column(length = 150)
    private String documento;

    @Column(length = 300)
    private String observacion;

    @Column(name = "creado_por")
    private Integer creadoPor;

    @Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
    private LocalDateTime creadoEn;

    @Column(name = "modificado_en")
    private LocalDateTime modificadoEn;

    protected VacacionGanada() {
    }

    public Integer getId() { return id; }
    public Trabajador getTrabajador() { return trabajador; }
    public int getAnio() { return anio; }
    public int getDias() { return dias; }
    public short getEstado() { return estado; }
    public LocalDate getPeriodoDesde() { return periodoDesde; }
    public LocalDate getPeriodoHasta() { return periodoHasta; }
    public String getDocumento() { return documento; }
    public String getObservacion() { return observacion; }
    public Integer getCreadoPor() { return creadoPor; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
    public LocalDateTime getModificadoEn() { return modificadoEn; }
}
