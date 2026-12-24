package pe.redsaludhuamanga.gestionpersonal.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import pe.redsaludhuamanga.gestionpersonal.domain.Establecimiento;
import pe.redsaludhuamanga.gestionpersonal.domain.Feriado;
import pe.redsaludhuamanga.gestionpersonal.domain.FeriadoFijo;
import pe.redsaludhuamanga.gestionpersonal.domain.Registro;
import pe.redsaludhuamanga.gestionpersonal.domain.Rol;
import pe.redsaludhuamanga.gestionpersonal.domain.TipoRegistro;
import pe.redsaludhuamanga.gestionpersonal.domain.Trabajador;
import pe.redsaludhuamanga.gestionpersonal.domain.Usuario;
import pe.redsaludhuamanga.gestionpersonal.domain.VacacionGanada;

import java.time.LocalDate;
import java.util.List;

/** Objetos que viajan entre el backend y el frontend (JSON). */
public final class Dtos {

    private Dtos() {
    }

    // ---------- Autenticación ----------
    public record LoginRequest(@NotBlank(message = "Ingrese su usuario") String username,
                               @NotBlank(message = "Ingrese su contraseña") String password) {
    }

    /**
     * establecimiento: al que pertenece el usuario (null si es un administrador sin establecimiento).
     * soloEstablecimiento: el único cuyos trabajadores puede ver, o null si ve todos.
     */
    public record SesionResponse(String token, String username, String nombre, String establecimiento, String iniciales,
                                 Rol rol, String soloEstablecimiento) {
    }

    // ---------- Usuarios ----------
    public record EstablecimientoDto(Integer id, String nombre) {
        public static EstablecimientoDto de(Establecimiento e) {
            return new EstablecimientoDto(e.getId(), e.getNombre());
        }
    }

    public record UsuarioDto(Integer id, String username, String nombre, String area, Rol rol,
                             EstablecimientoDto establecimiento, boolean activo) {
        public static UsuarioDto de(Usuario u) {
            return new UsuarioDto(u.getId(), u.getUsername(), u.getNombreCompleto(), u.getArea(), u.getRol(),
                    u.getEstablecimiento() == null ? null : EstablecimientoDto.de(u.getEstablecimiento()), u.isActivo());
        }
    }

    public record SugerenciaUsuarioDto(String nombre, String username, Integer establecimientoId) {
    }

    /** password: obligatoria al crear; al editar, vacía = no cambia. */
    public record UsuarioRequest(@NotNull(message = "Ingrese el usuario")
                                 @Pattern(regexp = "\\s*[A-Za-z0-9._-]{3,50}\\s*",
                                         message = "El usuario debe tener de 3 a 50 letras, números, puntos o guiones, sin espacios ni tildes")
                                 String username,
                                 @NotBlank(message = "Ingrese el nombre completo")
                                 @Size(max = 150, message = "El nombre no debe superar 150 caracteres") String nombre,
                                 @NotNull(message = "Seleccione el rol") Rol rol,
                                 Integer establecimientoId,
                                 @NotNull(message = "Indique si el usuario está activo") Boolean activo,
                                 String password) {
    }

    // ---------- Catálogos ----------
    public record TipoRegistroDto(Integer id, String codigo, String nombre, String nombreCorto, String color) {
        public static TipoRegistroDto de(TipoRegistro t) {
            return new TipoRegistroDto(t.getId(), t.getCodigo(), t.getNombre(), t.getNombreCorto(), t.getColor());
        }
    }

    // ---------- Trabajadores ----------
    public record TrabajadorDto(Integer id, String dni, String tipoDocumento, String apellidoPaterno,
                                String apellidoMaterno, String nombres, String nombreCompleto,
                                String cargo, String establecimiento, String regimenLaboral, String iniciales) {
        public static TrabajadorDto de(Trabajador t) {
            String ini = inicial(t.getNombres()) + inicial(t.getApellidoPaterno());
            return new TrabajadorDto(t.getId(), t.getDni(), t.getTipoDocumento().getNombre(), t.getApellidoPaterno(),
                    t.getApellidoMaterno(), t.getNombres(), t.getNombreCompleto(),
                    t.getCargo().getNombre(), t.getEstablecimiento().getNombre(), t.getRegimenLaboral(), ini.toUpperCase());
        }
    }

    public static String inicial(String s) {
        return s == null || s.isBlank() ? "" : s.trim().substring(0, 1);
    }

    // ---------- Registros ----------
    /** anioVacaciones: año del que se descuentan los días (null si no es de vacaciones). */
    public record RegistroDto(Integer id, Integer trabajadorId, TipoRegistroDto tipo, LocalDate fechaDesde,
                              LocalDate fechaHasta, int dias, String documento, Integer anioVacaciones) {
        public static RegistroDto de(Registro r) {
            return new RegistroDto(r.getId(), r.getTrabajador().getId(), TipoRegistroDto.de(r.getTipo()),
                    r.getFechaDesde(), r.getFechaHasta(), r.getDias(), r.getDocumento(),
                    r.getVacacion() == null ? null : r.getVacacion().getAnio());
        }
    }

    /** anioVacaciones: obligatorio en vacaciones; en los demás tipos se ignora. */
    public record RegistroRequest(@NotNull(message = "Seleccione el tipo de registro") Integer tipoId,
                                  @NotNull(message = "Ingrese la fecha desde") LocalDate fechaDesde,
                                  @NotNull(message = "Ingrese la fecha hasta") LocalDate fechaHasta,
                                  @Size(max = 150, message = "El documento no debe superar 150 caracteres") String documento,
                                  Integer anioVacaciones) {
    }

    // ---------- Resumen (paneles del detalle del trabajador) ----------
    public record ResumenTipoDto(TipoRegistroDto tipo, int diasMes, int diasAnio) {
    }

    /** Vacaciones ganadas de un año (tabla vacacion, estado activo) y los días ya usados de ellas (vacacion_uso). */
    public record VacacionPendienteDto(int anio, int dias, int usados, LocalDate fechaRegistro) {
        public static VacacionPendienteDto de(VacacionGanada v, int usados) {
            return new VacacionPendienteDto(v.getAnio(), v.getDias(), usados, v.getCreadoEn().toLocalDate());
        }

        public int saldo() {
            return Math.max(0, dias - usados);
        }
    }

    public record VacacionesDto(int usadosAnio, List<VacacionPendienteDto> pendientes, int usadosMes) {
    }

    public record ResumenDto(int anio, int mes, List<ResumenTipoDto> tipos, VacacionesDto vacaciones) {
    }

    // ---------- Feriados ----------
    /** Feriado de la plantilla: se repite cada año el mismo día y mes. */
    public record FeriadoFijoDto(Integer id, int mes, int dia, String nombre) {
        public static FeriadoFijoDto de(FeriadoFijo f) {
            return new FeriadoFijoDto(f.getId(), f.getMes(), f.getDia(), f.getNombre());
        }
    }

    public record FeriadoFijoRequest(@NotNull(message = "Seleccione el mes") Integer mes,
                                     @NotNull(message = "Ingrese el día") Integer dia,
                                     @NotBlank(message = "Ingrese el nombre del feriado")
                                     @Size(max = 100, message = "El nombre no debe superar 100 caracteres") String nombre) {
    }

    /** fechaOriginal: fecha según la plantilla (null si se agregó a mano). */
    public record FeriadoDto(Integer id, int anio, LocalDate fecha, LocalDate fechaOriginal, boolean trasladado,
                             Integer feriadoFijoId, String nombre, String documento) {
        public static FeriadoDto de(Feriado f) {
            return new FeriadoDto(f.getId(), f.getAnio(), f.getFecha(), f.getFechaOriginal(), f.isTrasladado(),
                    f.getFeriadoFijoId(), f.getNombre(), f.getDocumento());
        }
    }

    public record FeriadoRequest(@NotNull(message = "Ingrese la fecha del feriado") LocalDate fecha,
                                 @NotBlank(message = "Ingrese el nombre del feriado")
                                 @Size(max = 100, message = "El nombre no debe superar 100 caracteres") String nombre,
                                 @Size(max = 150, message = "La disposición no debe superar 150 caracteres") String documento) {
    }

    /** omitidos: feriados de la plantilla cuyo día ya estaba ocupado por otro feriado. */
    public record GeneracionFeriadosDto(int creados, List<String> omitidos) {
    }

    // ---------- Errores ----------
    public record ErrorDto(String titulo, String mensaje) {
    }
}
