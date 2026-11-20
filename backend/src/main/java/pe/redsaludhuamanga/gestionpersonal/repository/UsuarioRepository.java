package pe.redsaludhuamanga.gestionpersonal.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.redsaludhuamanga.gestionpersonal.domain.Usuario;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {
    Optional<Usuario> findByUsernameIgnoreCase(String username);
}
