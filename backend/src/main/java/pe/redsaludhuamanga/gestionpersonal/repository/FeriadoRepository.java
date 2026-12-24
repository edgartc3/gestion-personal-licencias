package pe.redsaludhuamanga.gestionpersonal.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.redsaludhuamanga.gestionpersonal.domain.Feriado;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface FeriadoRepository extends JpaRepository<Feriado, Integer> {

    List<Feriado> findByAnioOrderByFechaAsc(short anio);

    Optional<Feriado> findByFecha(LocalDate fecha);

    boolean existsByCreadoPor(Integer usuarioId);
}
