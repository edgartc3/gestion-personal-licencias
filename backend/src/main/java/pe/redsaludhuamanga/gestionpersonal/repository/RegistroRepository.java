package pe.redsaludhuamanga.gestionpersonal.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.redsaludhuamanga.gestionpersonal.domain.Registro;

import java.time.LocalDate;
import java.util.List;

public interface RegistroRepository extends JpaRepository<Registro, Integer> {

    /** Registros del trabajador que se cruzan con el rango [desde, hasta]. */
    @Query("""
            select r from Registro r
            where r.trabajador.id = :trabajadorId
              and r.fechaDesde <= :hasta and r.fechaHasta >= :desde
            order by r.fechaDesde
            """)
    List<Registro> enRango(@Param("trabajadorId") Integer trabajadorId,
                           @Param("desde") LocalDate desde,
                           @Param("hasta") LocalDate hasta);
}
