package pe.redsaludhuamanga.gestionpersonal.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.redsaludhuamanga.gestionpersonal.domain.Usuario;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {

    @EntityGraph(attributePaths = "establecimiento")
    Optional<Usuario> findByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);

    @EntityGraph(attributePaths = "establecimiento")
    Optional<Usuario> findByIdAndActivoTrue(Integer id);

    @EntityGraph(attributePaths = "establecimiento")
    List<Usuario> findAllByOrderByNombreCompletoAsc();
}
