package pe.redsaludhuamanga.gestionpersonal.service;

import org.openpdf.text.*;
import org.openpdf.text.pdf.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.redsaludhuamanga.gestionpersonal.domain.Registro;
import pe.redsaludhuamanga.gestionpersonal.domain.TipoRegistro;
import pe.redsaludhuamanga.gestionpersonal.domain.Trabajador;
import pe.redsaludhuamanga.gestionpersonal.repository.RegistroRepository;
import pe.redsaludhuamanga.gestionpersonal.repository.TipoRegistroRepository;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.VacacionPendienteDto;
import pe.redsaludhuamanga.gestionpersonal.web.dto.Dtos.VacacionesDto;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;

/**
 * Reporte PDF de vacaciones y licencias de un trabajador (OpenPDF).
 * Contiene: datos del trabajador, resumen de días por tipo, saldo de vacaciones y detalle de registros.
 */
@Service
@Transactional(readOnly = true)
public class ReporteService {

    /** Periodo usado cuando se pide todo el historial. */
    private static final LocalDate MINIMO = LocalDate.of(1900, 1, 1);
    private static final LocalDate MAXIMO = LocalDate.of(2999, 12, 31);

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DMY_HM = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final Color PRIMARIO = new Color(0x1F, 0x4E, 0x8C);
    private static final Color GRIS_TEXTO = new Color(0x5F, 0x6B, 0x7A);
    private static final Color GRIS_BORDE = new Color(0xD5, 0xDB, 0xE3);
    private static final Color FONDO_CABECERA = new Color(0xEE, 0xF3, 0xFA);
    private static final Color FONDO_TOTAL = new Color(0xF6, 0xF8, 0xFB);

    private static final Font TITULO = font(15, Font.BOLD, PRIMARIO);
    private static final Font SUBTITULO = font(10, Font.NORMAL, GRIS_TEXTO);
    private static final Font SECCION = font(11, Font.BOLD, PRIMARIO);
    private static final Font ETIQUETA = font(8.5f, Font.BOLD, GRIS_TEXTO);
    private static final Font TEXTO = font(9, Font.NORMAL, Color.BLACK);
    private static final Font TEXTO_NEGRITA = font(9, Font.BOLD, Color.BLACK);
    private static final Font NOTA = font(7.5f, Font.ITALIC, GRIS_TEXTO);
    private static final Font PIE = font(7.5f, Font.NORMAL, GRIS_TEXTO);

    private final TrabajadorService trabajadores;
    private final RegistroRepository registros;
    private final TipoRegistroRepository tipos;

    public ReporteService(TrabajadorService trabajadores, RegistroRepository registros, TipoRegistroRepository tipos) {
        this.trabajadores = trabajadores;
        this.registros = registros;
        this.tipos = tipos;
    }

    /**
     * @param desde   inicio del periodo; null junto con hasta = todo el historial
     * @param hasta   fin del periodo
     * @param tipoIds tipos a incluir; null o vacío = todos
     * @param usuario nombre de quien genera el reporte
     */
    public byte[] generar(Integer trabajadorId, LocalDate desde, LocalDate hasta,
                          Collection<Integer> tipoIds, String usuario) {
        Trabajador t = trabajadores.obtenerEntidad(trabajadorId);
        boolean historial = desde == null && hasta == null;
        LocalDate ini = desde != null ? desde : MINIMO;
        LocalDate fin = hasta != null ? hasta : MAXIMO;
        if (fin.isBefore(ini)) {
            throw new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, "Fechas no válidas",
                    "La fecha hasta no puede ser anterior a la fecha desde.");
        }

        List<TipoRegistro> tiposIncluidos = tipos.findAllByOrderByOrdenAsc().stream()
                .filter(x -> tipoIds == null || tipoIds.isEmpty() || tipoIds.contains(x.getId()))
                .toList();
        if (tiposIncluidos.isEmpty()) {
            throw new NegocioException(HttpStatus.UNPROCESSABLE_CONTENT, "Sin contenido",
                    "Seleccione al menos un tipo de registro para el reporte.");
        }
        List<Registro> regs = registros.enRango(trabajadorId, ini, fin).stream()
                .filter(r -> tiposIncluidos.stream().anyMatch(x -> x.getId().equals(r.getTipo().getId())))
                .toList();

        String periodo = historial ? "Todo el historial"
                : "Del " + DMY.format(ini) + " al " + DMY.format(fin);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 40, 40, 40, 50);
        PdfWriter writer = PdfWriter.getInstance(doc, out);
        writer.setPageEvent(new PiePagina("Generado el " + DMY_HM.format(LocalDateTime.now())
                + (usuario != null ? " por " + usuario : "")));
        doc.addTitle("Reporte de vacaciones y licencias - " + t.getNombreCompleto());
        doc.addAuthor("Red de Salud Huamanga");
        doc.open();

        encabezado(doc, periodo);
        datosTrabajador(doc, t);
        resumen(doc, tiposIncluidos, regs, ini, fin);
        if (tiposIncluidos.stream().anyMatch(TipoRegistro::esVacaciones)) {
            saldoVacaciones(doc, trabajadorId);
        }
        detalle(doc, regs, ini, fin);

        doc.close();
        return out.toByteArray();
    }

    // ---------------------------------------------------------------------

    private void encabezado(Document doc, String periodo) {
        Paragraph inst = new Paragraph("RED DE SALUD HUAMANGA · GESTIÓN DE PERSONAL", ETIQUETA);
        doc.add(inst);
        Paragraph titulo = new Paragraph("Reporte de vacaciones y licencias", TITULO);
        titulo.setSpacingBefore(4);
        doc.add(titulo);
        Paragraph p = new Paragraph("Periodo: " + periodo, SUBTITULO);
        p.setSpacingAfter(12);
        doc.add(p);
    }

    private void datosTrabajador(Document doc, Trabajador t) {
        PdfPTable tabla = new PdfPTable(new float[]{1.1f, 3f, 1.1f, 2f});
        tabla.setWidthPercentage(100);
        celdaDato(tabla, "Trabajador", t.getNombreCompleto());
        celdaDato(tabla, t.getTipoDocumento().getNombre(), t.getDni());
        celdaDato(tabla, "Cargo", t.getCargo().getNombre());
        celdaDato(tabla, "Régimen", t.getRegimenLaboral());
        celdaDato(tabla, "Establecimiento", t.getEstablecimiento().getNombre());
        celdaDato(tabla, "", "");
        tabla.setSpacingAfter(14);
        doc.add(tabla);
    }

    private void celdaDato(PdfPTable tabla, String etiqueta, String valor) {
        PdfPCell e = new PdfPCell(new Phrase(etiqueta, ETIQUETA));
        PdfPCell v = new PdfPCell(new Phrase(valor == null ? "" : valor, TEXTO));
        for (PdfPCell c : new PdfPCell[]{e, v}) {
            c.setBorder(Rectangle.BOTTOM);
            c.setBorderColor(GRIS_BORDE);
            c.setPadding(5);
            tabla.addCell(c);
        }
    }

    private void resumen(Document doc, List<TipoRegistro> tiposIncluidos, List<Registro> regs,
                         LocalDate ini, LocalDate fin) {
        doc.add(seccion("Resumen por tipo"));
        PdfPTable tabla = tabla(new float[]{4f, 1.3f, 1.3f}, "Tipo", "Registros", "Días");
        int totalRegs = 0;
        int totalDias = 0;
        for (TipoRegistro tipo : tiposIncluidos) {
            List<Registro> delTipo = regs.stream().filter(r -> r.getTipo().getId().equals(tipo.getId())).toList();
            int dias = delTipo.stream().mapToInt(r -> r.diasDentroDe(ini, fin)).sum();
            totalRegs += delTipo.size();
            totalDias += dias;
            tabla.addCell(celdaTipo(tipo));
            tabla.addCell(celda(String.valueOf(delTipo.size()), TEXTO, Element.ALIGN_RIGHT));
            tabla.addCell(celda(String.valueOf(dias), TEXTO, Element.ALIGN_RIGHT));
        }
        filaTotal(tabla, "Total", String.valueOf(totalRegs), String.valueOf(totalDias));
        doc.add(tabla);
        doc.add(nota("Vacaciones: días calendario. Demás tipos: solo días de lunes a viernes. "
                + "Se cuentan solo los días que caen dentro del periodo del reporte."));
    }

    private void saldoVacaciones(Document doc, Integer trabajadorId) {
        LocalDate hoy = LocalDate.now();
        VacacionesDto vac = trabajadores.resumen(trabajadorId, hoy.getYear(), hoy.getMonthValue()).vacaciones();
        List<VacacionPendienteDto> pendientes = vac.pendientes();

        doc.add(seccion("Saldo de vacaciones al " + DMY.format(hoy)));
        PdfPTable tabla = tabla(new float[]{1.6f, 2f, 1.4f, 1.4f, 1.6f},
                "Año", "Fecha de registro", "Días ganados", "Días usados", "Días pendientes");
        if (pendientes.isEmpty()) {
            PdfPCell c = celda("No tiene vacaciones ganadas pendientes.", NOTA, Element.ALIGN_LEFT);
            c.setColspan(5);
            tabla.addCell(c);
        }
        for (VacacionPendienteDto v : pendientes) {
            tabla.addCell(celda(String.valueOf(v.anio()), TEXTO, Element.ALIGN_LEFT));
            tabla.addCell(celda(v.fechaRegistro() == null ? "" : DMY.format(v.fechaRegistro()), TEXTO, Element.ALIGN_LEFT));
            tabla.addCell(celda(String.valueOf(v.dias()), TEXTO, Element.ALIGN_RIGHT));
            tabla.addCell(celda(String.valueOf(v.usados()), TEXTO, Element.ALIGN_RIGHT));
            tabla.addCell(celda(String.valueOf(v.saldo()), TEXTO, Element.ALIGN_RIGHT));
        }
        filaTotal(tabla, "Total",
                String.valueOf(pendientes.stream().mapToInt(VacacionPendienteDto::dias).sum()),
                String.valueOf(pendientes.stream().mapToInt(VacacionPendienteDto::usados).sum()),
                String.valueOf(pendientes.stream().mapToInt(VacacionPendienteDto::saldo).sum()));
        tabla.setSpacingAfter(6);
        doc.add(tabla);
    }

    private void detalle(Document doc, List<Registro> regs, LocalDate ini, LocalDate fin) {
        doc.add(seccion("Detalle de registros"));
        PdfPTable tabla = tabla(new float[]{0.5f, 2.6f, 1.25f, 1.25f, 0.8f, 2.8f},
                "N°", "Tipo", "Desde", "Hasta", "Días", "Documento de sustento");
        tabla.setHeaderRows(1);
        if (regs.isEmpty()) {
            PdfPCell c = celda("No hay registros en el periodo seleccionado.", NOTA, Element.ALIGN_LEFT);
            c.setColspan(6);
            tabla.addCell(c);
        }
        int n = 1;
        for (Registro r : regs) {
            tabla.addCell(celda(String.valueOf(n++), TEXTO, Element.ALIGN_RIGHT));
            tabla.addCell(celdaTipo(r.getTipo(), r.getVacacion() == null ? "" : " (año " + r.getVacacion().getAnio() + ")"));
            tabla.addCell(celda(DMY.format(r.getFechaDesde()), TEXTO, Element.ALIGN_LEFT));
            tabla.addCell(celda(DMY.format(r.getFechaHasta()), TEXTO, Element.ALIGN_LEFT));
            int dias = r.diasDentroDe(ini, fin);
            String txtDias = dias == r.getDias() ? String.valueOf(dias) : dias + "*";
            tabla.addCell(celda(txtDias, TEXTO, Element.ALIGN_RIGHT));
            tabla.addCell(celda(r.getDocumento() == null ? "—" : r.getDocumento(), TEXTO, Element.ALIGN_LEFT));
        }
        doc.add(tabla);
        if (regs.stream().anyMatch(r -> r.diasDentroDe(ini, fin) != r.getDias())) {
            doc.add(nota("* Registro que empieza o termina fuera del periodo: solo se cuentan los días dentro del periodo."));
        }
    }

    // ---------- Piezas reutilizables ----------

    private static Font font(float size, int estilo, Color color) {
        return FontFactory.getFont(FontFactory.HELVETICA, BaseFont.CP1252, size, estilo, color);
    }

    private static Paragraph seccion(String texto) {
        Paragraph p = new Paragraph(texto, SECCION);
        p.setSpacingBefore(10);
        p.setSpacingAfter(6);
        return p;
    }

    private static Paragraph nota(String texto) {
        Paragraph p = new Paragraph(texto, NOTA);
        p.setSpacingBefore(3);
        p.setSpacingAfter(6);
        return p;
    }

    private static PdfPTable tabla(float[] anchos, String... cabeceras) {
        PdfPTable tabla = new PdfPTable(anchos);
        tabla.setWidthPercentage(100);
        for (String h : cabeceras) {
            PdfPCell c = new PdfPCell(new Phrase(h, ETIQUETA));
            c.setBackgroundColor(FONDO_CABECERA);
            c.setBorderColor(GRIS_BORDE);
            c.setPadding(5);
            tabla.addCell(c);
        }
        return tabla;
    }

    private static PdfPCell celda(String texto, Font f, int alineacion) {
        PdfPCell c = new PdfPCell(new Phrase(texto, f));
        c.setHorizontalAlignment(alineacion);
        c.setBorderColor(GRIS_BORDE);
        c.setPadding(5);
        return c;
    }

    /** Nombre del tipo con un cuadrito de su color (el mismo del calendario). */
    private static PdfPCell celdaTipo(TipoRegistro tipo) {
        return celdaTipo(tipo, "");
    }

    private static PdfPCell celdaTipo(TipoRegistro tipo, String detalle) {
        Phrase ph = new Phrase();
        Chunk marca = new Chunk("\u00A0\u00A0\u00A0", TEXTO);
        marca.setBackground(color(tipo.getColor()), 0, 0, 0, -1);
        ph.add(marca);
        ph.add(new Chunk("\u00A0\u00A0", TEXTO));
        ph.add(new Chunk(tipo.getNombre() + detalle, TEXTO));
        PdfPCell c = new PdfPCell(ph);
        c.setBorderColor(GRIS_BORDE);
        c.setPadding(5);
        return c;
    }

    private static void filaTotal(PdfPTable tabla, String etiqueta, String... valores) {
        PdfPCell e = celda(etiqueta, TEXTO_NEGRITA, Element.ALIGN_LEFT);
        e.setBackgroundColor(FONDO_TOTAL);
        int columnasRestantes = tabla.getNumberOfColumns() - valores.length;
        e.setColspan(columnasRestantes);
        tabla.addCell(e);
        for (String v : valores) {
            PdfPCell c = celda(v, TEXTO_NEGRITA, Element.ALIGN_RIGHT);
            c.setBackgroundColor(FONDO_TOTAL);
            tabla.addCell(c);
        }
    }

    private static Color color(String hex) {
        try {
            return Color.decode(hex);
        } catch (RuntimeException e) {
            return GRIS_TEXTO;
        }
    }

    /** Pie de página: quién y cuándo generó el reporte, y "Página X de Y". */
    private static final class PiePagina extends PdfPageEventHelper {
        private final String texto;
        private PdfTemplate total;
        private BaseFont base;

        PiePagina(String texto) {
            this.texto = texto;
        }

        @Override
        public void onOpenDocument(PdfWriter writer, Document document) {
            total = writer.getDirectContent().createTemplate(30, 10);
            base = PIE.getCalculatedBaseFont(false);
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte cb = writer.getDirectContent();
            float y = document.bottom() - 22;
            cb.setColorStroke(GRIS_BORDE);
            cb.setLineWidth(0.5f);
            cb.moveTo(document.left(), y + 10);
            cb.lineTo(document.right(), y + 10);
            cb.stroke();

            cb.beginText();
            cb.setFontAndSize(base, PIE.getSize());
            cb.setColorFill(GRIS_TEXTO);
            cb.setTextMatrix(document.left(), y);
            cb.showText(texto);
            String pagina = "Página " + writer.getPageNumber() + " de ";
            float ancho = base.getWidthPoint(pagina, PIE.getSize());
            float x = document.right() - ancho - 14;
            cb.setTextMatrix(x, y);
            cb.showText(pagina);
            cb.endText();
            cb.addTemplate(total, x + ancho, y);
        }

        @Override
        public void onCloseDocument(PdfWriter writer, Document document) {
            total.beginText();
            total.setFontAndSize(base, PIE.getSize());
            total.setColorFill(GRIS_TEXTO);
            total.setTextMatrix(0, 0);
            total.showText(String.valueOf(writer.getPageNumber() - 1)); // ya avanzó a una página vacía
            total.endText();
        }
    }
}
