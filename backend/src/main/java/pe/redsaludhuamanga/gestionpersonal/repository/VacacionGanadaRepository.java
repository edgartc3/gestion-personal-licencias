package pe.redsaludhuamanga.gestionpersonal.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import pe.redsaludhuamanga.gestionpersonal.domain.VacacionGanada;

import java.util.List;
import java.util.Optional;

public interface VacacionGanadaRepository extends JpaRepository<VacacionGanada, Integer> {

    /** Vacaciones ganadas del trabajador en un estado y anteriores a un año, del año más reciente al más antiguo. */
    List<VacacionGanada> findByTrabajadorIdAndEstadoAndAnioLessThanOrderByAnioDesc(Integer trabajadorId, short estado, short anio);

    /** Bloquea la fila hasta terminar la transacción: dos registros simultáneos no pueden gastar el mismo saldo. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<VacacionGanada> findByTrabajadorIdAndAnio(Integer trabajadorId, short anio);

    boolean existsByCreadoPor(Integer usuarioId);
}
