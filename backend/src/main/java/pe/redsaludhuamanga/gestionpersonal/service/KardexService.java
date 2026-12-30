package pe.redsaludhuamanga.gestionpersonal.service;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.extensions.XSSFCellBorder.BorderSide;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.redsaludhuamanga.gestionpersonal.auth.Alcance;
import pe.redsaludhuamanga.gestionpersonal.domain.Establecimiento;
import pe.redsaludhuamanga.gestionpersonal.domain.PeriodoLaboral;
import pe.redsaludhuamanga.gestionpersonal.domain.Registro;
import pe.redsaludhuamanga.gestionpersonal.domain.TipoRegistro;
import pe.redsaludhuamanga.gestionpersonal.domain.Trabajador;
import pe.redsaludhuamanga.gestionpersonal.repository.PeriodoLaboralRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.RegistroRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.TipoRegistroRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.TrabajadorRepository;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Kardex de asistencia de todo el personal en Excel: una hoja por mes, una fila por trabajador,
 * una columna por día (vacía = día normal, o el código 1-10 del tipo de registro) y totales por código.
 * Quien reingresó figura en cada mes con el establecimiento, cargo y régimen que tenía entonces.
 * Sigue el formato del "Kardex U.E. 406 Red Hga." con una presentación más limpia:
 * cada código lleva el color de su tipo de registro (el mismo del calendario del sistema).
 */
@Service
@Transactional(readOnly = true)
public class KardexService {

    public static final String[] MESES = {"ENERO", "FEBRERO", "MARZO", "ABRIL", "MAYO", "JUNIO", "JULIO",
            "AGOSTO", "SETIEMBRE", "OCTUBRE", "NOVIEMBRE", "DICIEMBRE"};

    /** Abreviaturas de las columnas de totales, en el orden de los códigos 1 a 10. */
    private static final String[] ABREVIATURAS = {"LE", "AP", "MP", "G", "FI", "V", "LC", "MO", "HE", "O"};
    /** Nombres de la leyenda, como en el formato original (se usan si el tipo no existe en la base). */
    private static final String[] LEYENDA = {"LIC. POR ENFERMEDAD", "LIC. POR ASUNTOS PERSONALES",
            "LIC. POR MOTIVOS PARTICULARES", "LIC. POR GRAVIDEZ", "FALTAS INJUSTIFICADAS", "VACACIONES",
            "LIC. POR CAPACITACION", "VIAJE POR MISION OFICIAL", "COMP. POR HORAS EXTRAS", "OTROS"};
    private static final char[] LETRA_DIA = {'L', 'M', 'M', 'J', 'V', 'S', 'D'};
    private static final DateTimeFormatter DMY_HM = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    // Columnas (base 0)
    private static final String[] CABECERAS = {"N°", "APELLIDOS Y NOMBRES", "DNI N°", "CARGO", "RÉGIMEN LABORAL", "EE.SS."};
    private static final int[] ANCHOS = {5, 40, 11, 26, 17, 40};
    private static final int COL_DIA1 = CABECERAS.length;                // G
    private static final int COL_TOTAL1 = COL_DIA1 + 31;                 // AL
    private static final int COL_OBS = COL_TOTAL1 + ABREVIATURAS.length; // AV
    // Leyenda: dos bloques de 5 códigos sobre las columnas de los días
    private static final int COL_LEYENDA1 = COL_DIA1 + 1;
    private static final int COL_LEYENDA2 = COL_DIA1 + 15;
    private static final int ANCHO_LEYENDA = 12; // columnas que ocupa el nombre del tipo
    // Filas (base 0)
    private static final int FILA_TITULO = 1;
    private static final int FILA_NUMEROS = 8;    // fila 9: n.° de día y códigos de los totales
    private static final int FILA_CABECERA = 9;   // fila 10: letra del día y abreviaturas
    private static final int FILA_DATOS = 10;     // fila 11 en adelante

    // Paleta (tonos institucionales sobrios)
    private static final byte[] AZUL_OSCURO = rgb(0x1F, 0x38, 0x64);
    private static final byte[] AZUL_TEXTO = rgb(0x44, 0x54, 0x6A);
    private static final byte[] AZUL_CLARO = rgb(0xDD, 0xE6, 0xF3);
    private static final byte[] AZUL_FINDE = rgb(0xB4, 0xC6, 0xE0);
    private static final byte[] GRIS_FINDE = rgb(0xF2, 0xF2, 0xF2);
    private static final byte[] GRIS_SIN_DIA = rgb(0xD9, 0xD9, 0xD9);
    private static final byte[] GRIS_BORDE = rgb(0xBF, 0xBF, 0xBF);
    private static final byte[] GRIS_N = rgb(0xA6, 0xA6, 0xA6);
    private static final byte[] GRIS_NOTA = rgb(0x7F, 0x7F, 0x7F);
    private static final byte[] TEXTO = rgb(0x26, 0x26, 0x26);
    private static final byte[] BLANCO = rgb(0xFF, 0xFF, 0xFF);
    private static final byte[] ROJO_DOMINGO = rgb(0xC0, 0x00, 0x00);
    private static final byte[] FONDO_TOTAL = rgb(0xE9, 0xEE, 0xF6);
    private static final String FUENTE = "Calibri";

    private final TrabajadorRepository trabajadores;
    private final RegistroRepository registros;
    private final TipoRegistroRepository tipos;
    private final PeriodoLaboralRepository periodos;
    private final Alcance alcance;

    public KardexService(TrabajadorRepository trabajadores, RegistroRepository registros, TipoRegistroRepository tipos,
                         PeriodoLaboralRepository periodos, Alcance alcance) {
        this.trabajadores = trabajadores;
        this.registros = registros;
        this.tipos = tipos;
        this.periodos = periodos;
        this.alcance = alcance;
    }

    /** @param meses meses 1-12 a incluir (una hoja por mes, en orden) */
    public byte[] generar(int anio, Collection<Integer> meses) {
        if (anio < 2000 || anio > 2100) {
            throw new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, "Año no válido", "Seleccione un año válido.");
        }
        SortedSet<Integer> mesesOrden = new TreeSet<>(meses == null ? List.of() : meses);
        if (mesesOrden.isEmpty() || mesesOrden.first() < 1 || mesesOrden.last() > 12) {
            throw new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, "Sin meses",
                    "Seleccione al menos un mes para el reporte.");
        }

        // Solo el personal que el usuario puede ver (null = todos los establecimientos)
        Integer establecimientoId = alcance.establecimientoId();

        // Registros del periodo cubierto por los meses elegidos, agrupados por trabajador
        LocalDate ini = YearMonth.of(anio, mesesOrden.first()).atDay(1);
        LocalDate fin = YearMonth.of(anio, mesesOrden.last()).atEndOfMonth();
        Map<Integer, List<Registro>> porTrabajador = registros.todosEnRango(ini, fin, establecimientoId).stream()
                .collect(Collectors.groupingBy(r -> r.getTrabajador().getId()));

        // Personal activo + quien tenga registros en el periodo aunque hoy esté inactivo
        Map<Integer, Trabajador> personal = new LinkedHashMap<>();
        trabajadores.activos(establecimientoId).forEach(t -> personal.put(t.getId(), t));
        Map<Integer, List<PeriodoLaboral>> anteriores = periodos.todos().stream()
                .collect(Collectors.groupingBy(p -> p.getTrabajador().getId()));
        // Activos que hoy están en otro establecimiento: hoja a hoja se ve si estuvieron en este
        anteriores.values().stream().map(l -> l.getFirst().getTrabajador()).filter(Trabajador::isActivo)
                .forEach(t -> personal.putIfAbsent(t.getId(), t));
        porTrabajador.values().forEach(l -> personal.putIfAbsent(l.getFirst().getTrabajador().getId(), l.getFirst().getTrabajador()));
        List<Trabajador> lista = personal.values().stream()
                .sorted(Comparator.comparing(Trabajador::getApellidos, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Trabajador::getNombres, String.CASE_INSENSITIVE_ORDER))
                .toList();

        // Nombre y color de cada código (1-10) desde la tabla tipo_registro
        Map<Integer, TipoRegistro> porId = new HashMap<>();
        tipos.findAll().forEach(t -> porId.put(t.getId(), t));
        String[] nombres = new String[10];
        byte[][] colores = new byte[10][];
        for (int i = 0; i < 10; i++) {
            TipoRegistro t = porId.get(i + 1);
            nombres[i] = t == null ? LEYENDA[i]
                    : t.getNombre().toUpperCase(Locale.ROOT).replaceFirst("^LICENCIA ", "LIC. ");
            colores[i] = hex(t == null ? null : t.getColor());
        }

        Map<Integer, List<Fila>> filasPorMes = new HashMap<>();
        for (int mes : mesesOrden) {
            YearMonth ym = YearMonth.of(anio, mes);
            filasPorMes.put(mes, lista.stream()
                    .flatMap(t -> filas(t, anteriores.getOrDefault(t.getId(), List.of()), ym, establecimientoId).stream()).toList());
        }
        long total = filasPorMes.values().stream().flatMap(List::stream).map(f -> f.trabajador().getId()).distinct().count();
        String generado = "Generado el " + DMY_HM.format(LocalDateTime.now()) + "  ·  "
                + total + (total == 1 ? " trabajador" : " trabajadores");

        try (SXSSFWorkbook wb = new SXSSFWorkbook(200)) {
            wb.setCompressTempFiles(true);
            Estilos e = new Estilos(wb, colores);
            for (int mes : mesesOrden) {
                hoja(wb, e, YearMonth.of(anio, mes), filasPorMes.get(mes), porTrabajador, nombres, generado);
            }
            wb.setForceFormulaRecalculation(true);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            wb.dispose();
            return out.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** Nombre del archivo: "Kardex_Red_Hga_2026_TODO.xlsx" o, con algunos meses, "Kardex_Red_Hga_2026 (ENERO-MARZO).xlsx". */
    public static String nombreArchivo(int anio, Collection<Integer> meses) {
        SortedSet<Integer> m = new TreeSet<>(meses);
        String sufijo = m.size() == 12 ? "_TODO"
                : " (" + m.stream().map(x -> MESES[x - 1]).collect(Collectors.joining("-")) + ")";
        if (sufijo.length() > 60) sufijo = " (" + m.size() + " meses)";
        return "Kardex_Red_Hga_" + anio + sufijo + ".xlsx";
    }

    // ---------------------------------------------------------------------

    /** Una fila de la hoja. desde y hasta: periodo de labores de la fila; null = sin límite. */
    private record Fila(Trabajador trabajador, String cargo, String regimen, String establecimiento,
                        LocalDate desde, LocalDate hasta) {
        boolean incluye(LocalDate ini, LocalDate fin) {
            return (desde == null || !ini.isBefore(desde)) && (hasta == null || !fin.isAfter(hasta));
        }
    }

    /**
     * Filas del trabajador en un mes: una con sus datos actuales o, si reingresó, una por cada periodo que laboró
     * ese mes (ninguna si no laboró). Con un establecimiento, solo los periodos en él.
     */
    private static List<Fila> filas(Trabajador t, List<PeriodoLaboral> anteriores, YearMonth ym, Integer establecimientoId) {
        LocalDate ini = ym.atDay(1);
        LocalDate fin = ym.atEndOfMonth();
        List<Fila> l = new ArrayList<>();
        for (PeriodoLaboral p : anteriores) {
            if ((p.getFechaInicio() == null || !p.getFechaInicio().isAfter(fin)) && !p.getFechaFin().isBefore(ini)
                    && permitido(p.getEstablecimiento(), establecimientoId)) {
                l.add(new Fila(t, p.getCargo().getNombre(), p.getRegimenLaboral(), p.getEstablecimiento().getNombre(),
                        p.getFechaInicio(), p.getFechaFin()));
            }
        }
        boolean reingreso = !anteriores.isEmpty();
        if (permitido(t.getEstablecimiento(), establecimientoId) && (!reingreso || !t.getFechaInicio().isAfter(fin)
                && (t.getFechaFin() == null || !t.getFechaFin().isBefore(ini)))) {
            l.add(new Fila(t, t.getCargo().getNombre(), t.getRegimenLaboral(), t.getEstablecimiento().getNombre(),
                    reingreso ? t.getFechaInicio() : null, reingreso ? t.getFechaFin() : null));
        }
        return l;
    }

    private static boolean permitido(Establecimiento e, Integer establecimientoId) {
        return establecimientoId == null || establecimientoId.equals(e.getId());
    }

    private void hoja(SXSSFWorkbook wb, Estilos e, YearMonth ym, List<Fila> lista,
                      Map<Integer, List<Registro>> porTrabajador, String[] nombres, String generado) {
        String nombreMes = MESES[ym.getMonthValue() - 1];
        SXSSFSheet s = wb.createSheet(nombreMes);
        s.setZoom(90);
        s.setDisplayGridlines(false);
        int diasMes = ym.lengthOfMonth();
        boolean[] finDeSemana = new boolean[32];
        for (int d = 1; d <= diasMes; d++) {
            DayOfWeek dow = ym.atDay(d).getDayOfWeek();
            finDeSemana[d] = dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY;
        }

        // Anchos de columna
        for (int c = 0; c < ANCHOS.length; c++) s.setColumnWidth(c, ANCHOS[c] * 256);
        for (int d = 0; d < 31; d++) s.setColumnWidth(COL_DIA1 + d, (int) (4.3 * 256));
        for (int c = 0; c < ABREVIATURAS.length; c++) s.setColumnWidth(COL_TOTAL1 + c, (int) (5.2 * 256));
        s.setColumnWidth(COL_OBS, 50 * 256);

        // ----- Encabezado institucional (filas 2 a 5) -----
        fila(s, 0, 8f);
        Row rTitulo = fila(s, FILA_TITULO, 30f);
        texto(rTitulo, 0, "KARDEX DE ASISTENCIA DE PERSONAL - " + ym.getYear(), e.titulo);
        unir(s, FILA_TITULO, FILA_TITULO, 0, COL_DIA1 - 1);
        Row rRed = fila(s, 2, 18f);
        texto(rRed, 0, "RED DE SALUD HUAMANGA", e.subtitulo);
        unir(s, 2, 2, 0, COL_DIA1 - 1);
        fila(s, 3, 18f);
        Row rMes = fila(s, 4, 22f);
        texto(rMes, 0, "MES", e.mesEtiqueta);
        texto(rMes, 1, nombreMes + " " + ym.getYear(), e.mes);
        texto(rMes, 2, generado, e.nota);
        unir(s, 4, 4, 2, COL_DIA1 - 1);
        fila(s, 5, 18f);
        fila(s, 6, 18f);
        fila(s, 7, 8f);

        // ----- Leyenda de códigos (filas 3 a 7, sobre las columnas de los días) -----
        for (int i = 0; i < 10; i++) {
            int filaLey = FILA_TITULO + 1 + i % 5; // filas 3 a 7
            int col = i < 5 ? COL_LEYENDA1 : COL_LEYENDA2;
            Row r = s.getRow(filaLey);
            numero(r, col, i + 1, e.leyendaCodigo[i]);
            texto(r, col + 1, " " + nombres[i], e.leyendaTexto);
            unir(s, filaLey, filaLey, col + 1, col + ANCHO_LEYENDA);
        }

        // ----- Filas 9 y 10: encabezados de la tabla -----
        Row rn = fila(s, FILA_NUMEROS, 18f);
        Row rc = fila(s, FILA_CABECERA, 18f);
        for (int c = 0; c < CABECERAS.length; c++) {
            texto(rn, c, CABECERAS[c], e.cabecera);
            texto(rc, c, "", e.cabecera);
            unir(s, FILA_NUMEROS, FILA_CABECERA, c, c);
        }
        for (int d = 1; d <= 31; d++) {
            int col = COL_DIA1 + d - 1;
            if (d <= diasMes) {
                DayOfWeek dow = ym.atDay(d).getDayOfWeek();
                numero(rn, col, d, finDeSemana[d] ? e.diaNumeroFinde : e.diaNumero);
                texto(rc, col, String.valueOf(LETRA_DIA[dow.getValue() - 1]),
                        dow == DayOfWeek.SUNDAY ? e.diaLetraDomingo : finDeSemana[d] ? e.diaLetraFinde : e.diaLetra);
            } else {
                texto(rn, col, "", e.sinDia);
                texto(rc, col, "", e.sinDia);
            }
        }
        for (int c = 0; c < ABREVIATURAS.length; c++) {
            numero(rn, COL_TOTAL1 + c, c + 1, e.leyendaCodigo[c]);
            texto(rc, COL_TOTAL1 + c, ABREVIATURAS[c], e.abreviatura[c]);
        }
        texto(rn, COL_OBS, "OBSERVACIONES", e.cabecera);
        texto(rc, COL_OBS, "", e.cabecera);
        unir(s, FILA_NUMEROS, FILA_CABECERA, COL_OBS, COL_OBS);

        // ----- Filas de trabajadores -----
        LocalDate iniMes = ym.atDay(1);
        LocalDate finMes = ym.atEndOfMonth();
        int n = 0;
        for (Fila f : lista) {
            Trabajador t = f.trabajador();
            List<Registro> delMes = porTrabajador.getOrDefault(t.getId(), List.of()).stream()
                    .filter(x -> !x.getFechaDesde().isAfter(finMes) && !x.getFechaHasta().isBefore(iniMes)
                            && f.incluye(x.getFechaDesde(), x.getFechaHasta()))
                    .toList();
            int filaIdx = FILA_DATOS + n;
            Row r = s.createRow(filaIdx);
            r.setHeightInPoints(16.5f);
            numero(r, 0, ++n, e.numero);
            texto(r, 1, (t.getApellidos() + " " + t.getNombres()).toUpperCase(Locale.ROOT), e.nombre);
            texto(r, 2, t.getDni(), e.centro);
            texto(r, 3, f.cargo(), e.dato);
            texto(r, 4, f.regimen(), e.dato);
            texto(r, 5, f.establecimiento(), e.dato);

            for (int d = 1; d <= 31; d++) {
                int col = COL_DIA1 + d - 1;
                if (d > diasMes || !f.incluye(ym.atDay(d), ym.atDay(d))) { // no existe o no laboraba (reingreso)
                    texto(r, col, "", e.sinDia);
                    continue;
                }
                LocalDate dia = ym.atDay(d);
                Optional<Registro> reg = delMes.stream().filter(x -> x.cuenta(dia)).findFirst();
                if (reg.isPresent()) {
                    int cod = codigo(reg.get().getTipo());
                    numero(r, col, cod, e.codigo[cod - 1]);
                } else {
                    // Día sin incidencias: celda vacía (conserva el sombreado de sábados y domingos)
                    texto(r, col, "", finDeSemana[d] ? e.normalFinde : e.normal);
                }
            }

            // Totales por código: fórmulas, para que se actualicen si se corrige un día a mano
            String rango = col(COL_DIA1) + (filaIdx + 1) + ":" + col(COL_DIA1 + 30) + (filaIdx + 1);
            for (int c = 0; c < ABREVIATURAS.length; c++) {
                formula(r, COL_TOTAL1 + c, "COUNTIF(" + rango + "," + (c + 1) + ")", e.total[c]);
            }
            texto(r, COL_OBS, observaciones(delMes), e.observacion);
        }

        // ----- Fila de totales -----
        int ultima = FILA_DATOS + Math.max(n, 1) - 1;
        Row rt = s.createRow(FILA_DATOS + n);
        rt.setHeightInPoints(20f);
        texto(rt, 0, "TOTAL DEL MES", e.totalEtiqueta);
        for (int c = 1; c < COL_DIA1; c++) texto(rt, c, "", e.totalEtiqueta);
        unir(s, FILA_DATOS + n, FILA_DATOS + n, 0, COL_DIA1 - 1);
        for (int d = 1; d <= 31; d++) {
            int c = COL_DIA1 + d - 1;
            if (d > diasMes || n == 0) {
                texto(rt, c, "", d > diasMes ? e.sinDia : e.totalFila);
            } else {
                // Trabajadores con alguna incidencia ese día (celdas con código numérico)
                formula(rt, c, "COUNT(" + col(c) + (FILA_DATOS + 1) + ":" + col(c) + (ultima + 1) + ")", e.totalFila);
            }
        }
        for (int c = 0; c < ABREVIATURAS.length; c++) {
            int cc = COL_TOTAL1 + c;
            if (n == 0) texto(rt, cc, "", e.totalFila);
            else formula(rt, cc, "SUM(" + col(cc) + (FILA_DATOS + 1) + ":" + col(cc) + (ultima + 1) + ")", e.totalFila);
        }
        texto(rt, COL_OBS, "", e.totalFila);

        // ----- Nota al pie -----
        Row rNota = s.createRow(FILA_DATOS + n + 2);
        texto(rNota, 1, "Celda vacía = día laborado sin incidencias.  Gris = no laboraba en esa fecha (reingresos).  Los números indican el código de la incidencia (ver leyenda).  "
                + "Sábados y domingos sombreados.  Se cuentan días calendario.", e.nota);

        // Inmovilizar encabezados y datos del trabajador; filtros; impresión en A4 horizontal
        s.createFreezePane(COL_DIA1, FILA_DATOS);
        if (n > 0) {
            // Solo en los datos del trabajador: en las columnas angostas la flecha taparía el encabezado
            s.setAutoFilter(new CellRangeAddress(FILA_CABECERA, FILA_DATOS + n - 1, 0, COL_DIA1 - 1));
        }
        s.setRepeatingRows(new CellRangeAddress(FILA_NUMEROS, FILA_CABECERA, -1, -1));
        PrintSetup ps = s.getPrintSetup();
        ps.setPaperSize(PrintSetup.A4_PAPERSIZE);
        ps.setLandscape(true);
        ps.setFitWidth((short) 1);
        ps.setFitHeight((short) 0);
        s.setFitToPage(true);
        s.setHorizontallyCenter(true);
        s.setMargin(PageMargin.LEFT, 0.3);
        s.setMargin(PageMargin.RIGHT, 0.3);
        s.setMargin(PageMargin.TOP, 0.5);
        s.setMargin(PageMargin.BOTTOM, 0.5);
        s.getFooter().setLeft("&8Kardex de asistencia - " + nombreMes + " " + ym.getYear());
        s.getFooter().setRight("&8Página &P de &N");
    }

    /** Código del Kardex (1-10) = id del tipo de registro; si no hay, 10 (OTROS). */
    private static int codigo(TipoRegistro tipo) {
        Integer id = tipo.getId();
        return id != null && id >= 1 && id <= 10 ? id : 10;
    }

    /** Documentos de sustento de los registros del mes, p. ej. "Vacaciones 01/01-30/01: Res. Dir. N° 245-2026". */
    private static String observaciones(List<Registro> delMes) {
        return delMes.stream()
                .filter(r -> r.getDocumento() != null && !r.getDocumento().isBlank())
                .map(r -> r.getTipo().getNombreCorto() + " " + dm(r.getFechaDesde()) + "-" + dm(r.getFechaHasta())
                        + ": " + r.getDocumento())
                .distinct()
                .collect(Collectors.joining("; "));
    }

    private static String dm(LocalDate d) {
        return String.format("%02d/%02d", d.getDayOfMonth(), d.getMonthValue());
    }

    private static String col(int c) {
        return CellReference.convertNumToColString(c);
    }

    private static Row fila(Sheet s, int idx, float alto) {
        Row r = s.getRow(idx);
        if (r == null) r = s.createRow(idx);
        r.setHeightInPoints(alto);
        return r;
    }

    private static void unir(Sheet s, int fila1, int fila2, int col1, int col2) {
        if (fila1 != fila2 || col1 != col2) s.addMergedRegion(new CellRangeAddress(fila1, fila2, col1, col2));
    }

    private static void texto(Row r, int col, String valor, CellStyle estilo) {
        Cell c = r.createCell(col);
        c.setCellValue(valor == null ? "" : valor);
        if (estilo != null) c.setCellStyle(estilo);
    }

    private static void numero(Row r, int col, int valor, CellStyle estilo) {
        Cell c = r.createCell(col);
        c.setCellValue(valor);
        c.setCellStyle(estilo);
    }

    private static void formula(Row r, int col, String formula, CellStyle estilo) {
        Cell c = r.createCell(col);
        c.setCellFormula(formula);
        c.setCellStyle(estilo);
    }

    private static byte[] rgb(int r, int g, int b) {
        return new byte[]{(byte) r, (byte) g, (byte) b};
    }

    /** "#2986E2" → bytes RGB; gris si el color no es válido. */
    private static byte[] hex(String color) {
        try {
            int v = Integer.parseInt(color.replace("#", "").trim(), 16);
            return rgb(v >> 16 & 0xFF, v >> 8 & 0xFF, v & 0xFF);
        } catch (RuntimeException ex) {
            return rgb(0x8A, 0x96, 0xA3);
        }
    }

    /** Mezcla el color con blanco (factor 0 = igual, 1 = blanco): fondos suaves por tipo. */
    private static byte[] aclarar(byte[] c, double factor) {
        return rgb(mezcla(c[0], 255, factor), mezcla(c[1], 255, factor), mezcla(c[2], 255, factor));
    }

    /** Oscurece el color (factor 0 = igual, 1 = negro): texto legible sobre el fondo suave. */
    private static byte[] oscurecer(byte[] c, double factor) {
        return rgb(mezcla(c[0], 0, factor), mezcla(c[1], 0, factor), mezcla(c[2], 0, factor));
    }

    private static int mezcla(byte canal, int destino, double factor) {
        int v = canal & 0xFF;
        return (int) Math.round(v + (destino - v) * factor);
    }

    /** Estilos compartidos por todas las hojas (Excel admite un número limitado de estilos). */
    private static final class Estilos {
        final CellStyle titulo, subtitulo, mesEtiqueta, mes, nota, leyendaTexto;
        final CellStyle cabecera, diaNumero, diaNumeroFinde, diaLetra, diaLetraFinde, diaLetraDomingo, sinDia;
        final CellStyle numero, nombre, dato, centro, normal, normalFinde, observacion;
        final CellStyle totalEtiqueta, totalFila;
        /** Por código 1-10 (índice 0-9): color del tipo de registro. */
        final CellStyle[] leyendaCodigo = new CellStyle[10], abreviatura = new CellStyle[10],
                codigo = new CellStyle[10], total = new CellStyle[10];

        Estilos(Workbook wb, byte[][] colores) {
            short sinCeros = wb.createDataFormat().getFormat("0;-0;;@"); // los ceros se ven en blanco

            titulo = estilo(wb, fuente(wb, 18, true, AZUL_OSCURO), null, HorizontalAlignment.LEFT, false);
            subtitulo = estilo(wb, fuente(wb, 12, true, AZUL_TEXTO), null, HorizontalAlignment.LEFT, false);
            mesEtiqueta = estilo(wb, fuente(wb, 10, true, BLANCO), AZUL_TEXTO, HorizontalAlignment.CENTER, false);
            mes = estilo(wb, fuente(wb, 12, true, BLANCO), AZUL_OSCURO, HorizontalAlignment.CENTER, false);
            nota = estilo(wb, fuente(wb, 9, false, GRIS_NOTA, true), null, HorizontalAlignment.LEFT, false);
            nota.setIndention((short) 1);
            leyendaTexto = estilo(wb, fuente(wb, 9, false, TEXTO), null, HorizontalAlignment.LEFT, false);

            Font fCabecera = fuente(wb, 10, true, BLANCO);
            cabecera = estilo(wb, fCabecera, AZUL_OSCURO, HorizontalAlignment.CENTER, true);
            cabecera.setWrapText(true);
            Font fDia = fuente(wb, 9, true, AZUL_OSCURO);
            diaNumero = estilo(wb, fDia, AZUL_CLARO, HorizontalAlignment.CENTER, true);
            diaNumeroFinde = estilo(wb, fDia, AZUL_FINDE, HorizontalAlignment.CENTER, true);
            Font fLetra = fuente(wb, 9, false, AZUL_TEXTO);
            diaLetra = estilo(wb, fLetra, AZUL_CLARO, HorizontalAlignment.CENTER, true);
            diaLetraFinde = estilo(wb, fLetra, AZUL_FINDE, HorizontalAlignment.CENTER, true);
            diaLetraDomingo = estilo(wb, fuente(wb, 9, true, ROJO_DOMINGO), AZUL_FINDE, HorizontalAlignment.CENTER, true);
            sinDia = estilo(wb, fuente(wb, 9, false, TEXTO), GRIS_SIN_DIA, HorizontalAlignment.CENTER, true);

            Font fDato = fuente(wb, 10, false, TEXTO);
            numero = estilo(wb, fuente(wb, 9, false, GRIS_NOTA), null, HorizontalAlignment.CENTER, true);
            nombre = estilo(wb, fuente(wb, 10, true, TEXTO), null, HorizontalAlignment.LEFT, true);
            nombre.setIndention((short) 1);
            dato = estilo(wb, fDato, null, HorizontalAlignment.LEFT, true);
            dato.setIndention((short) 1);
            centro = estilo(wb, fDato, null, HorizontalAlignment.CENTER, true);
            Font fN = fuente(wb, 9, false, GRIS_N);
            normal = estilo(wb, fN, null, HorizontalAlignment.CENTER, true);
            normalFinde = estilo(wb, fN, GRIS_FINDE, HorizontalAlignment.CENTER, true);
            observacion = estilo(wb, fuente(wb, 9, false, AZUL_TEXTO), null, HorizontalAlignment.LEFT, true);
            observacion.setIndention((short) 1);

            Font fTotal = fuente(wb, 10, true, AZUL_OSCURO);
            totalEtiqueta = estilo(wb, fTotal, FONDO_TOTAL, HorizontalAlignment.RIGHT, true);
            totalEtiqueta.setIndention((short) 1);
            totalFila = estilo(wb, fTotal, FONDO_TOTAL, HorizontalAlignment.CENTER, true);
            totalFila.setDataFormat(sinCeros);
            for (CellStyle st : new CellStyle[]{totalEtiqueta, totalFila}) {
                ((XSSFCellStyle) st).setBorderTop(BorderStyle.MEDIUM);
                ((XSSFCellStyle) st).setBorderColor(BorderSide.TOP, new XSSFColor(AZUL_OSCURO, null));
            }

            Font fLeyenda = fuente(wb, 10, true, BLANCO);
            for (int i = 0; i < 10; i++) {
                byte[] color = colores[i];
                byte[] oscuro = oscurecer(color, 0.25);
                leyendaCodigo[i] = estilo(wb, fLeyenda, color, HorizontalAlignment.CENTER, true);
                abreviatura[i] = estilo(wb, fuente(wb, 9, true, oscuro), aclarar(color, 0.75), HorizontalAlignment.CENTER, true);
                codigo[i] = estilo(wb, fuente(wb, 10, true, oscuro), aclarar(color, 0.78), HorizontalAlignment.CENTER, true);
                total[i] = estilo(wb, fuente(wb, 10, true, oscuro), aclarar(color, 0.92), HorizontalAlignment.CENTER, true);
                total[i].setDataFormat(sinCeros);
            }
        }

        private static Font fuente(Workbook wb, int tamano, boolean negrita, byte[] color) {
            return fuente(wb, tamano, negrita, color, false);
        }

        private static Font fuente(Workbook wb, int tamano, boolean negrita, byte[] color, boolean cursiva) {
            XSSFFont f = (XSSFFont) wb.createFont();
            f.setFontName(FUENTE);
            f.setFontHeightInPoints((short) tamano);
            f.setBold(negrita);
            f.setItalic(cursiva);
            if (color != null) f.setColor(new XSSFColor(color, null));
            return f;
        }

        private static CellStyle estilo(Workbook wb, Font f, byte[] fondo, HorizontalAlignment alineacion, boolean borde) {
            XSSFCellStyle s = (XSSFCellStyle) wb.createCellStyle();
            s.setFont(f);
            s.setVerticalAlignment(VerticalAlignment.CENTER);
            if (alineacion != null) s.setAlignment(alineacion);
            if (fondo != null) {
                s.setFillForegroundColor(new XSSFColor(fondo, null));
                s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            }
            if (borde) {
                XSSFColor gris = new XSSFColor(GRIS_BORDE, null);
                s.setBorderTop(BorderStyle.THIN);
                s.setBorderBottom(BorderStyle.THIN);
                s.setBorderLeft(BorderStyle.THIN);
                s.setBorderRight(BorderStyle.THIN);
                for (BorderSide lado : BorderSide.values()) {
                    if (lado != BorderSide.DIAGONAL) s.setBorderColor(lado, gris);
                }
            }
            return s;
        }
    }
}
