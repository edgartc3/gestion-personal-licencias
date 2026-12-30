package pe.redsaludhuamanga.gestionpersonal.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.redsaludhuamanga.gestionpersonal.domain.Registro;

import java.time.LocalDate;
import java.util.List;

public interface RegistroRepository extends JpaRepository<Registro, Integer> {

    /** Registros del trabajador que se cruzan con el rango [desde, hasta]. */
    @Query("""
            select r from Registro r
            where r.trabajador.id = :trabajadorId
              and r.fechaDesde <= :hasta and r.fechaHasta >= :desde
            order by r.fechaDesde
            """)
    List<Registro> enRango(@Param("trabajadorId") Integer trabajadorId,
                           @Param("desde") LocalDate desde,
                           @Param("hasta") LocalDate hasta);

    /** Registros que se cruzan con el rango [desde, hasta], de quienes están o estuvieron en un establecimiento,
     *  o de todos si es null (Kardex general). */
    @Query("""
            select r from Registro r join fetch r.trabajador t join fetch t.cargo join fetch t.establecimiento
            where r.fechaDesde <= :hasta and r.fechaHasta >= :desde
              and (:establecimientoId is null or t.establecimiento.id = :establecimientoId
                   or exists (select 1 from PeriodoLaboral p where p.trabajador = t and p.establecimiento.id = :establecimientoId))
            order by r.fechaDesde
            """)
    List<Registro> todosEnRango(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta,
                                @Param("establecimientoId") Integer establecimientoId);

    /** Si hay registros que empiezan entre dos fechas, ambas incluidas. */
    boolean existsByTrabajadorIdAndFechaDesdeBetween(Integer trabajadorId, LocalDate desde, LocalDate hasta);

    boolean existsByTrabajadorIdAndFechaHastaGreaterThan(Integer trabajadorId, LocalDate fecha);

    boolean existsByCreadoPor(Integer usuarioId);
}
