package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** Una licencia, vacación, falta, etc. de un trabajador entre dos fechas (inclusive). */
@Entity
@Table(name = "registro")
public class Registro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trabajador_id", nullable = false)
    private Trabajador trabajador;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "tipo_id", nullable = false)
    private TipoRegistro tipo;

    @Column(name = "fecha_desde", nullable = false)
    private LocalDate fechaDesde;

    @Column(name = "fecha_hasta", nullable = false)
    private LocalDate fechaHasta;

    @Column(length = 150)
    private String documento;

    @Column(name = "creado_por")
    private Integer creadoPor;

    @Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
    private LocalDateTime creadoEn;

    @Column(name = "modificado_en")
    private LocalDateTime modificadoEn;

    protected Registro() {
    }

    public Registro(Trabajador trabajador, TipoRegistro tipo, LocalDate desde, LocalDate hasta,
                    String documento, Integer creadoPor) {
        this.trabajador = trabajador;
        this.tipo = tipo;
        this.fechaDesde = desde;
        this.fechaHasta = hasta;
        this.documento = documento;
        this.creadoPor = creadoPor;
    }

    public void actualizar(TipoRegistro tipo, LocalDate desde, LocalDate hasta, String documento) {
        this.tipo = tipo;
        this.fechaDesde = desde;
        this.fechaHasta = hasta;
        this.documento = documento;
        this.modificadoEn = LocalDateTime.now();
    }

    /** Días calendario, contando ambos extremos. */
    public int getDias() {
        return (int) ChronoUnit.DAYS.between(fechaDesde, fechaHasta) + 1;
    }

    /** Días de este registro que caen dentro de [desde, hasta]. */
    public int diasDentroDe(LocalDate desde, LocalDate hasta) {
        LocalDate ini = fechaDesde.isAfter(desde) ? fechaDesde : desde;
        LocalDate fin = fechaHasta.isBefore(hasta) ? fechaHasta : hasta;
        return fin.isBefore(ini) ? 0 : (int) ChronoUnit.DAYS.between(ini, fin) + 1;
    }

    public Integer getId() { return id; }
    public Trabajador getTrabajador() { return trabajador; }
    public TipoRegistro getTipo() { return tipo; }
    public LocalDate getFechaDesde() { return fechaDesde; }
    public LocalDate getFechaHasta() { return fechaHasta; }
    public String getDocumento() { return documento; }
}
