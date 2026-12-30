package pe.redsaludhuamanga.gestionpersonal.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.redsaludhuamanga.gestionpersonal.domain.VacacionUso;

import java.util.List;

public interface VacacionUsoRepository extends JpaRepository<VacacionUso, Integer> {

    /** Días usados de unas vacaciones ganadas. */
    interface Usados {
        Integer getVacacionId();
        Long getDias();
    }

    /** Días usados de cada año de vacaciones del trabajador (solo los años con algún uso). */
    @Query("""
            select u.vacacion.id as vacacionId, sum(u.dias) as dias from VacacionUso u
            where u.vacacion.trabajador.id = :trabajadorId
            group by u.vacacion.id
            """)
    List<Usados> usadosPorVacacion(@Param("trabajadorId") Integer trabajadorId);

    /** Usos de las vacaciones de un año, con su registro. */
    @Query("""
            select u from VacacionUso u join fetch u.registro r
            where u.vacacion.trabajador.id = :trabajadorId and u.vacacion.anio = :anio
            order by r.fechaDesde
            """)
    List<VacacionUso> delAnio(@Param("trabajadorId") Integer trabajadorId, @Param("anio") short anio);

    /** Días usados de unas vacaciones ganadas, sin contar un registro (el que se edita) si se indica. */
    @Query("""
            select coalesce(sum(u.dias), 0) from VacacionUso u
            where u.vacacion.id = :vacacionId and (:idExcluido is null or u.registro.id <> :idExcluido)
            """)
    long usados(@Param("vacacionId") Integer vacacionId, @Param("idExcluido") Integer idExcluido);
}
