package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Feriado de un año concreto: copiado de la plantilla o agregado a mano (tabla feriado). */
@Entity
@Table(name = "feriado")
public class Feriado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private short anio;

    @Column(nullable = false)
    private LocalDate fecha;

    /** Fecha según la plantilla; null si se agregó a mano. */
    @Column(name = "fecha_original")
    private LocalDate fechaOriginal;

    @Column(name = "feriado_fijo_id")
    private Integer feriadoFijoId;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(length = 150)
    private String documento;

    @Column(name = "creado_por")
    private Integer creadoPor;

    @Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
    private LocalDateTime creadoEn;

    @Column(name = "modificado_en")
    private LocalDateTime modificadoEn;

    protected Feriado() {
    }

    public Feriado(LocalDate fecha, String nombre, String documento, Integer creadoPor) {
        this.anio = (short) fecha.getYear();
        this.fecha = fecha;
        this.nombre = nombre;
        this.documento = documento;
        this.creadoPor = creadoPor;
    }

    public static Feriado dePlantilla(FeriadoFijo fijo, int anio, Integer creadoPor) {
        Feriado f = new Feriado(fijo.enAnio(anio), fijo.getNombre(), null, creadoPor);
        f.fechaOriginal = f.fecha;
        f.feriadoFijoId = fijo.getId();
        return f;
    }

    public void actualizar(LocalDate fecha, String nombre, String documento) {
        this.fecha = fecha;
        this.nombre = nombre;
        this.documento = documento;
        this.modificadoEn = LocalDateTime.now();
    }

    public boolean isTrasladado() {
        return fechaOriginal != null && !fechaOriginal.equals(fecha);
    }

    public Integer getId() { return id; }
    public int getAnio() { return anio; }
    public LocalDate getFecha() { return fecha; }
    public LocalDate getFechaOriginal() { return fechaOriginal; }
    public Integer getFeriadoFijoId() { return feriadoFijoId; }
    public String getNombre() { return nombre; }
    public String getDocumento() { return documento; }
}
