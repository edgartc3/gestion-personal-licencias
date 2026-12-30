package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;
import org.apache.commons.lang3.StringUtils;

import java.time.LocalDateTime;

/** Resultado de un job para un año (tabla job_ejecucion). */
@Entity
@Table(name = "job_ejecucion")
public class JobEjecucion {

    public static final String CORRECTO = "CORRECTO";
    public static final String ERROR = "ERROR";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 50)
    private String job;

    @Column(nullable = false)
    private short anio;

    @Column(nullable = false, length = 10)
    private String estado;

    @Column(nullable = false)
    private int intentos;

    @Column(nullable = false)
    private int registrados;

    @Column(nullable = false)
    private int omitidos;

    @Column(length = 500)
    private String mensaje;

    @Column(name = "ejecutado_en", nullable = false)
    private LocalDateTime ejecutadoEn;

    protected JobEjecucion() {
    }

    public JobEjecucion(String job, int anio) {
        this.job = job;
        this.anio = (short) anio;
    }

    public void correcto(int registrados, int omitidos) {
        intento(CORRECTO, registrados, omitidos, null);
    }

    public void error(String mensaje) {
        intento(ERROR, 0, 0, StringUtils.left(mensaje, 500));
    }

    private void intento(String estado, int registrados, int omitidos, String mensaje) {
        this.estado = estado;
        this.registrados = registrados;
        this.omitidos = omitidos;
        this.mensaje = mensaje;
        this.intentos++;
        this.ejecutadoEn = LocalDateTime.now();
    }

    public boolean esCorrecto() { return CORRECTO.equals(estado); }
    public String getEstado() { return estado; }
    public int getIntentos() { return intentos; }
    public int getRegistrados() { return registrados; }
    public int getOmitidos() { return omitidos; }
    public String getMensaje() { return mensaje; }
}
