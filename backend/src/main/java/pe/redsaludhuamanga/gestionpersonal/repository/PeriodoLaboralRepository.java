package pe.redsaludhuamanga.gestionpersonal.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import pe.redsaludhuamanga.gestionpersonal.domain.PeriodoLaboral;

import java.util.List;

public interface PeriodoLaboralRepository extends JpaRepository<PeriodoLaboral, Integer> {

    /** Todos los periodos anteriores, del más antiguo al más reciente (solo los tienen quienes reingresaron). */
    @Query("""
            select p from PeriodoLaboral p join fetch p.trabajador t join fetch t.tipoDocumento join fetch t.cargo
            join fetch t.establecimiento join fetch p.cargo join fetch p.establecimiento order by p.fechaFin
            """)
    List<PeriodoLaboral> todos();
}
