package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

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

    /** Año de vacaciones del que se descuentan los días: uno en vacaciones; vacío en los demás tipos. */
    @OneToMany(mappedBy = "registro", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<VacacionUso> usos = new ArrayList<>();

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

    /** Descuenta todos los días del registro de esas vacaciones ganadas; null si no es de vacaciones. */
    public void usarVacacion(VacacionGanada vacacion) {
        if (vacacion == null) {
            usos.clear();
        } else if (usos.isEmpty()) {
            usos.add(new VacacionUso(this, vacacion, getDias()));
        } else {
            usos.get(0).actualizar(vacacion, getDias());
        }
    }

    /** Vacaciones ganadas de las que se descuenta, o null si no es de vacaciones. */
    public VacacionGanada getVacacion() {
        return usos.isEmpty() ? null : usos.get(0).getVacacion();
    }

    /** Días calendario del registro, contando ambos extremos (en todos los tipos). */
    public int getDias() {
        return diasDentroDe(fechaDesde, fechaHasta);
    }

    /** Días que cuenta este registro dentro de [desde, hasta]. */
    public int diasDentroDe(LocalDate desde, LocalDate hasta) {
        LocalDate ini = fechaDesde.isAfter(desde) ? fechaDesde : desde;
        LocalDate fin = fechaHasta.isBefore(hasta) ? fechaHasta : hasta;
        return contar(ini, fin);
    }

    /** Si el registro ocupa ese día. */
    public boolean cuenta(LocalDate dia) {
        return !dia.isBefore(fechaDesde) && !dia.isAfter(fechaHasta);
    }

    /** Días calendario entre dos fechas (ambas incluidas), también sábados y domingos. */
    public static int contar(LocalDate desde, LocalDate hasta) {
        return hasta.isBefore(desde) ? 0 : (int) ChronoUnit.DAYS.between(desde, hasta) + 1;
    }

    public Integer getId() { return id; }
    public Trabajador getTrabajador() { return trabajador; }
    public TipoRegistro getTipo() { return tipo; }
    public LocalDate getFechaDesde() { return fechaDesde; }
    public LocalDate getFechaHasta() { return fechaHasta; }
    public String getDocumento() { return documento; }
}
