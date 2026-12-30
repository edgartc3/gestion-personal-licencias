package pe.redsaludhuamanga.gestionpersonal.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.redsaludhuamanga.gestionpersonal.domain.Trabajador;

import java.util.List;
import java.util.Optional;

public interface TrabajadorRepository extends JpaRepository<Trabajador, Integer> {

    Optional<Trabajador> findByDni(String dni);

    /** Busca por número de documento (prefijo) o por apellidos y nombres (contiene, con o sin tildes).
     *  establecimientoId null = todos. Los inactivos, solo si se piden, van al final. */
    @EntityGraph(attributePaths = {"tipoDocumento", "cargo", "establecimiento"})
    @Query("""
            select t from Trabajador t
            where (t.activo = true or :inactivos = true)
              and (:establecimientoId is null or t.establecimiento.id = :establecimientoId)
              and (t.dni like concat(:q, '%')
                   or collate(concat(t.apellidoPaterno, ' ', coalesce(concat(t.apellidoMaterno, ' '), ''), t.nombres) as Modern_Spanish_CI_AI)
                      like concat('%', :q, '%'))
            order by t.activo desc, t.apellidoPaterno, t.apellidoMaterno, t.nombres
            """)
    List<Trabajador> buscar(@Param("q") String q, @Param("establecimientoId") Integer establecimientoId,
                            @Param("inactivos") boolean inactivos);

    /** Trabajadores activos en orden alfabético, de un establecimiento o de todos si es null (Kardex general y alta de usuarios). */
    @Query("""
            select t from Trabajador t
            where t.activo = true
              and (:establecimientoId is null or t.establecimiento.id = :establecimientoId)
            order by t.apellidoPaterno, t.apellidoMaterno, t.nombres
            """)
    @EntityGraph(attributePaths = {"tipoDocumento", "cargo", "establecimiento"})
    List<Trabajador> activos(@Param("establecimientoId") Integer establecimientoId);
}
