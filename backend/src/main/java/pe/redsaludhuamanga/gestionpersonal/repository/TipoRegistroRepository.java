package pe.redsaludhuamanga.gestionpersonal.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.redsaludhuamanga.gestionpersonal.domain.TipoRegistro;

import java.util.List;

public interface TipoRegistroRepository extends JpaRepository<TipoRegistro, Integer> {
    List<TipoRegistro> findAllByOrderByOrdenAsc();
}
