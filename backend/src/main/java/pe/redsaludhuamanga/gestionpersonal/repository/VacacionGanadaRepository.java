package pe.redsaludhuamanga.gestionpersonal.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.redsaludhuamanga.gestionpersonal.domain.VacacionGanada;

import java.util.List;
import java.util.Optional;

public interface VacacionGanadaRepository extends JpaRepository<VacacionGanada, Integer> {

    /** Vacaciones ganadas del trabajador en un estado y anteriores a un año, del año más reciente al más antiguo. */
    List<VacacionGanada> findByTrabajadorIdAndEstadoAndAnioLessThanOrderByAnioDesc(Integer trabajadorId, short estado, short anio);

    /** Bloquea la fila hasta terminar la transacción: dos registros simultáneos no pueden gastar el mismo saldo. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<VacacionGanada> findByTrabajadorIdAndAnio(Integer trabajadorId, short anio);

    /** Las vacaciones de un año, sin bloquear la fila: solo para consultar. */
    @Query("select v from VacacionGanada v where v.trabajador.id = :trabajadorId and v.anio = :anio")
    Optional<VacacionGanada> consultar(@Param("trabajadorId") Integer trabajadorId, @Param("anio") short anio);

    List<VacacionGanada> findByAnio(short anio);

    /** Años con vacaciones ganadas registradas, en cualquier estado menos adelanto (3). */
    @Query("select v.anio from VacacionGanada v where v.trabajador.id = :trabajadorId and v.estado <> 3")
    List<Short> anios(@Param("trabajadorId") Integer trabajadorId);

    boolean existsByCreadoPor(Integer usuarioId);
}
