package pe.redsaludhuamanga.gestionpersonal.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.redsaludhuamanga.gestionpersonal.domain.Trabajador;

import java.util.List;

public interface TrabajadorRepository extends JpaRepository<Trabajador, Integer> {

    /** Busca por DNI (prefijo) o por apellidos/nombres (contiene). */
    @Query("""
            select t from Trabajador t
            where t.activo = true
              and (t.dni like concat(:q, '%')
                   or upper(concat(t.apellidos, ' ', t.nombres)) like upper(concat('%', :q, '%')))
            order by t.apellidos, t.nombres
            """)
    List<Trabajador> buscar(@Param("q") String q);

    /** Trabajadores activos en orden alfabético (Kardex general). */
    List<Trabajador> findByActivoTrueOrderByApellidosAscNombresAsc();
}
