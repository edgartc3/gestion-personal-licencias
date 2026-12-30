package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;
import java.util.Set;

@Entity
@Table(name = "tipo_registro")
public class TipoRegistro {

    /** Código del tipo de vacaciones: se valida contra los días disponibles del trabajador. */
    public static final String VACACIONES = "VACACIONES";

    public static final String ENFERMEDAD = "ENFERMEDAD";
    /** Tipos sin goce de remuneraciones o injustificados: no generan vacaciones. */
    public static final Set<String> NO_GENERAN_VACACIONES = Set.of("MOTIVOS_PARTICULARES", "FALTAS", "SIN_GOCE_HABER");

    @Id
    private Integer id;

    @Column(nullable = false, length = 30)
    private String codigo;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(name = "nombre_corto", nullable = false, length = 40)
    private String nombreCorto;

    @Column(nullable = false, length = 7, columnDefinition = "char(7)")
    private String color;

    @Column(nullable = false)
    private int orden;

    protected TipoRegistro() {
    }

    public Integer getId() { return id; }
    public String getCodigo() { return codigo; }
    public String getNombre() { return nombre; }
    public String getNombreCorto() { return nombreCorto; }
    public String getColor() { return color; }
    public int getOrden() { return orden; }

    public boolean esVacaciones() {
        return VACACIONES.equals(codigo);
    }
}
