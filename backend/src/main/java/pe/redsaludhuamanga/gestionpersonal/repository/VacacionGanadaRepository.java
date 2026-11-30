package pe.redsaludhuamanga.gestionpersonal.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.redsaludhuamanga.gestionpersonal.domain.VacacionGanada;

import java.util.List;

public interface VacacionGanadaRepository extends JpaRepository<VacacionGanada, Integer> {

    /** Vacaciones ganadas del trabajador en un estado, del año más reciente al más antiguo. */
    List<VacacionGanada> findByTrabajadorIdAndEstadoOrderByAnioDesc(Integer trabajadorId, short estado);
}
