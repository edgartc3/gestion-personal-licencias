package pe.redsaludhuamanga.gestionpersonal.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.redsaludhuamanga.gestionpersonal.domain.FeriadoFijo;

import java.util.List;
import java.util.Optional;

public interface FeriadoFijoRepository extends JpaRepository<FeriadoFijo, Integer> {

    List<FeriadoFijo> findAllByOrderByMesAscDiaAsc();

    Optional<FeriadoFijo> findByMesAndDia(short mes, short dia);
}
