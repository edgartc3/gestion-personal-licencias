package pe.redsaludhuamanga.gestionpersonal.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pe.redsaludhuamanga.gestionpersonal.domain.Registro;
import pe.redsaludhuamanga.gestionpersonal.domain.TipoRegistro;
import pe.redsaludhuamanga.gestionpersonal.domain.Trabajador;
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

    public record SesionResponse(String token, String username, String nombre, String area, String iniciales) {
    }

    // ---------- Catálogos ----------
    public record TipoRegistroDto(Integer id, String codigo, String nombre, String nombreCorto, String color) {
        public static TipoRegistroDto de(TipoRegistro t) {
            return new TipoRegistroDto(t.getId(), t.getCodigo(), t.getNombre(), t.getNombreCorto(), t.getColor());
        }
    }

    // ---------- Trabajadores ----------
    public record TrabajadorDto(Integer id, String dni, String apellidos, String nombres, String nombreCompleto,
                                String cargo, String establecimiento, String regimenLaboral, String iniciales) {
        public static TrabajadorDto de(Trabajador t) {
            String ini = inicial(t.getNombres()) + inicial(t.getApellidos());
            return new TrabajadorDto(t.getId(), t.getDni(), t.getApellidos(), t.getNombres(), t.getNombreCompleto(),
                    t.getCargo(), t.getEstablecimiento(), t.getRegimenLaboral(), ini.toUpperCase());
        }
    }

    public static String inicial(String s) {
        return s == null || s.isBlank() ? "" : s.trim().substring(0, 1);
    }

    // ---------- Registros ----------
    public record RegistroDto(Integer id, Integer trabajadorId, TipoRegistroDto tipo, LocalDate fechaDesde,
                              LocalDate fechaHasta, int dias, String documento) {
        public static RegistroDto de(Registro r) {
            return new RegistroDto(r.getId(), r.getTrabajador().getId(), TipoRegistroDto.de(r.getTipo()),
                    r.getFechaDesde(), r.getFechaHasta(), r.getDias(), r.getDocumento());
        }
    }

    public record RegistroRequest(@NotNull(message = "Seleccione el tipo de registro") Integer tipoId,
                                  @NotNull(message = "Ingrese la fecha desde") LocalDate fechaDesde,
                                  @NotNull(message = "Ingrese la fecha hasta") LocalDate fechaHasta,
                                  @Size(max = 150, message = "El documento no debe superar 150 caracteres") String documento) {
    }

    // ---------- Resumen (paneles del detalle del trabajador) ----------
    public record ResumenTipoDto(TipoRegistroDto tipo, int diasMes, int diasAnio) {
    }

    /** Días de vacaciones pendientes de un año (tabla vacacion_ganada, estado activo). */
    public record VacacionPendienteDto(int anio, int dias, LocalDate fechaRegistro) {
        public static VacacionPendienteDto de(VacacionGanada v) {
            return new VacacionPendienteDto(v.getAnio(), v.getDias(), v.getCreadoEn().toLocalDate());
        }
    }

    public record VacacionesDto(int usadosAnio, List<VacacionPendienteDto> pendientes, int usadosMes) {
    }

    public record ResumenDto(int anio, int mes, List<ResumenTipoDto> tipos, VacacionesDto vacaciones) {
    }

    // ---------- Errores ----------
    public record ErrorDto(String titulo, String mensaje) {
    }
}
