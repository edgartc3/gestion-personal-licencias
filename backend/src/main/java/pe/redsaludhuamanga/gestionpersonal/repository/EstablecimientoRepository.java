package pe.redsaludhuamanga.gestionpersonal.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.redsaludhuamanga.gestionpersonal.domain.Establecimiento;

import java.util.List;

public interface EstablecimientoRepository extends JpaRepository<Establecimiento, Integer> {
    List<Establecimiento> findAllByOrderByNombreAsc();
}
