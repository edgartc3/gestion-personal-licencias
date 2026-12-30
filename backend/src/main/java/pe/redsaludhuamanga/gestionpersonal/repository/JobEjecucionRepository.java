package pe.redsaludhuamanga.gestionpersonal.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.redsaludhuamanga.gestionpersonal.domain.JobEjecucion;

import java.util.Optional;

public interface JobEjecucionRepository extends JpaRepository<JobEjecucion, Integer> {

    Optional<JobEjecucion> findByJobAndAnio(String job, short anio);
}
