package pe.redsaludhuamanga.gestionpersonal.service;

import jakarta.persistence.EntityManager;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import pe.redsaludhuamanga.gestionpersonal.auth.Alcance;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

/** Kardex en Excel de quien reingresó en otro establecimiento. Usa la base local; se revierte al terminar. */
@SpringBootTest
@Transactional
class KardexServiceTests {

    private static final String DNI = "ZZPRUEBA01";

    @Autowired KardexService kardex;
    @Autowired EntityManager em;
    @MockitoBean Alcance alcance;

    private Integer antes, ahora;
    private String nombreAntes, nombreAhora;

    /** Laboró hasta el 10 de marzo de 2026 en un establecimiento y desde el 20 de mayo en otro. */
    @BeforeEach
    void datos() {
        antes = (Integer) uno("SELECT MIN(id) FROM establecimiento");
        ahora = (Integer) uno("SELECT MAX(id) FROM establecimiento");
        nombreAntes = (String) uno("SELECT nombre FROM establecimiento WHERE id = " + antes);
        nombreAhora = (String) uno("SELECT nombre FROM establecimiento WHERE id = " + ahora);
        ejecutar("""
                INSERT INTO trabajador (dni, tipo_documento_id, apellido_paterno, nombres, genero_id, cargo_id, condicion_laboral_id,
                    establecimiento_id, regimen_laboral, fecha_inicio)
                SELECT '%s', MIN(d.id), 'PRUEBA', 'ANA', (SELECT MIN(id) FROM genero), (SELECT MIN(id) FROM cargo),
                    (SELECT MIN(id) FROM condicion_laboral), %d, 'Regimen 276', '2026-05-20' FROM tipo_documento d""".formatted(DNI, ahora));
        ejecutar("""
                INSERT INTO periodo_laboral (trabajador_id, establecimiento_id, cargo_id, condicion_laboral_id, regimen_laboral, fecha_inicio, fecha_fin)
                SELECT id, %d, cargo_id, condicion_laboral_id, 'Regimen 1057 (CAS)', '2024-01-01', '2026-03-10' FROM trabajador WHERE dni = '%s'"""
                .formatted(antes, DNI));
        for (String f : List.of("'2026-03-09', '2026-03-10'", "'2026-05-20', '2026-05-22'")) {
            ejecutar("INSERT INTO registro (trabajador_id, tipo_id, fecha_desde, fecha_hasta) SELECT id, 1, " + f
                    + " FROM trabajador WHERE dni = '" + DNI + "'");
        }
    }

    private Object uno(String sql) {
        return em.createNativeQuery(sql).getSingleResult();
    }

    private void ejecutar(String sql) {
        em.createNativeQuery(sql).executeUpdate();
    }

    /** Filas del trabajador en cada hoja: "establecimiento|régimen|días con código 1". */
    private List<List<String>> filas(Integer establecimiento, Integer... meses) throws Exception {
        when(alcance.establecimientoId()).thenReturn(establecimiento);
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(kardex.generar(2026, List.of(meses))))) {
            return IntStream.range(0, meses.length).mapToObj(i -> StreamSupport.stream(wb.getSheetAt(i).spliterator(), false)
                    .filter(r -> r.getCell(2) != null && r.getCell(2).getCellType() == CellType.STRING
                            && DNI.equals(r.getCell(2).getStringCellValue()))
                    .map(KardexServiceTests::resumen).toList()).toList();
        }
    }

    private static String resumen(Row r) {
        return r.getCell(5).getStringCellValue() + "|" + r.getCell(4).getStringCellValue() + "|" + IntStream.rangeClosed(1, 31)
                .filter(d -> r.getCell(5 + d).getCellType() == CellType.NUMERIC).boxed().toList();
    }

    @Test
    void cadaMesMuestraElEstablecimientoDeEntonces() throws Exception {
        String marzo = nombreAntes + "|Regimen 1057 (CAS)|[9, 10]";
        String mayo = nombreAhora + "|Regimen 276|[20, 21, 22]";
        // En abril no laboró
        assertEquals(List.of(List.of(marzo), List.of(), List.of(mayo)), filas(null, 3, 4, 5));
        assertEquals(List.of(List.of(marzo), List.of(), List.of()), filas(antes, 3, 4, 5));
        assertEquals(List.of(List.of(), List.of(), List.of(mayo)), filas(ahora, 3, 4, 5));
    }

    @Test
    void siCesaYReingresaElMismoMesTieneDosFilas() throws Exception {
        ejecutar("UPDATE p SET fecha_fin = '2026-05-04' FROM periodo_laboral p JOIN trabajador t ON t.id = p.trabajador_id WHERE t.dni = '" + DNI + "'");
        assertEquals(List.of(List.of(nombreAntes + "|Regimen 1057 (CAS)|[]", nombreAhora + "|Regimen 276|[20, 21, 22]")), filas(null, 5));
    }
}
