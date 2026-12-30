package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Días de vacaciones ganados por un trabajador en un año (tabla vacacion). */
@Entity
@Table(name = "vacacion")
public class VacacionGanada {

    /** Valores de la columna estado. */
    public static final short INACTIVO = 0;
    public static final short ACTIVO = 1;
    public static final short USADO = 2;
    /** Año del que se adelantaron días sin haber registrado las ganadas: dias es null. Pasa a ACTIVO al registrarlas. */
    public static final short ADELANTO = 3;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trabajador_id", nullable = false)
    private Trabajador trabajador;

    @Column(nullable = false)
    private short anio;

    /** Días ganados; null solo en un adelanto, hasta que el administrador los registre al año siguiente. */
    private Integer dias;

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

    /** Vacaciones activas de un año; el periodo de servicio es el año calendario. */
    public VacacionGanada(Trabajador trabajador, int anio, Integer dias, String documento, Integer creadoPor) {
        this.trabajador = trabajador;
        this.anio = (short) anio;
        this.dias = dias;
        this.estado = ACTIVO;
        this.periodoDesde = LocalDate.of(anio, 1, 1);
        this.periodoHasta = LocalDate.of(anio, 12, 31);
        this.documento = documento;
        this.creadoPor = creadoPor;
    }

    /** Vacaciones de un año en curso, creadas para descontar de ellas un adelanto. */
    public static VacacionGanada adelanto(Trabajador trabajador, int anio, Integer creadoPor) {
        VacacionGanada v = new VacacionGanada(trabajador, anio, null, null, creadoPor);
        v.estado = ADELANTO;
        return v;
    }

    /** El año terminó y se registran las vacaciones ganadas de verdad; los adelantos siguen descontados. */
    public void registrarGanadas(int dias, String documento) {
        this.dias = dias;
        this.documento = documento;
        this.estado = ACTIVO;
        this.modificadoEn = LocalDateTime.now();
    }

    public void setObservacion(String observacion) { this.observacion = observacion; }

    public boolean esAdelanto() { return estado == ADELANTO; }

    public Integer getId() { return id; }
    public Trabajador getTrabajador() { return trabajador; }
    public int getAnio() { return anio; }
    public Integer getDias() { return dias; }
    public short getEstado() { return estado; }
    public LocalDate getPeriodoDesde() { return periodoDesde; }
    public LocalDate getPeriodoHasta() { return periodoHasta; }
    public String getDocumento() { return documento; }
    public String getObservacion() { return observacion; }
    public Integer getCreadoPor() { return creadoPor; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
    public LocalDateTime getModificadoEn() { return modificadoEn; }
}
