package pe.redsaludhuamanga.gestionpersonal.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 50, unique = true)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "nombre_completo", nullable = false, length = 150)
    private String nombreCompleto;

    /** Opcional: ya no se pide en el formulario de usuarios. */
    @Column(length = 100)
    private String area;

    @Column(nullable = false)
    private boolean activo = true;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Rol rol;

    /** Obligatorio para los usuarios normales. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "establecimiento_id")
    private Establecimiento establecimiento;

    @Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
    private LocalDateTime creadoEn;

    protected Usuario() {
    }

    public Usuario(String username, String passwordHash, String nombreCompleto, String area,
                   Rol rol, Establecimiento establecimiento, boolean activo) {
        this.passwordHash = passwordHash;
        this.area = area;
        actualizar(username, nombreCompleto, rol, establecimiento, activo);
    }

    public final void actualizar(String username, String nombreCompleto, Rol rol,
                                 Establecimiento establecimiento, boolean activo) {
        this.username = username;
        this.nombreCompleto = nombreCompleto;
        this.rol = rol;
        this.establecimiento = establecimiento;
        this.activo = activo;
    }

    public void cambiarPassword(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public Integer getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public String getNombreCompleto() { return nombreCompleto; }
    public String getArea() { return area; }
    public boolean isActivo() { return activo; }
    public Rol getRol() { return rol; }
    public Establecimiento getEstablecimiento() { return establecimiento; }
}
