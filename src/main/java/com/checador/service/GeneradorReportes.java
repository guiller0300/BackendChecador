package com.checador.service;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRParameter;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import net.sf.jasperreports.engine.export.ooxml.JRXlsxExporter;
import net.sf.jasperreports.export.SimpleExporterInput;
import net.sf.jasperreports.export.SimpleOutputStreamExporterOutput;
import net.sf.jasperreports.export.SimpleXlsxReportConfiguration;

/**
 * Llena las plantillas de src/main/resources/reportes (*.jrxml, Jaspersoft Studio 6) y las exporta a PDF o Excel.
 * Cada plantilla se compila la primera vez que se usa y se guarda en memoria.
 */
@Component
public class GeneradorReportes {

	public enum Formato {
		PDF("application/pdf", "pdf"),
		XLSX("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "xlsx");

		public final String tipo;
		public final String extension;

		Formato(String tipo, String extension) {
			this.tipo = tipo;
			this.extension = extension;
		}

		public static Formato de(String texto) {
			if (texto == null || texto.isBlank() || texto.equalsIgnoreCase("pdf")) return PDF;
			if (texto.equalsIgnoreCase("xlsx") || texto.equalsIgnoreCase("excel")) return XLSX;
			throw new IllegalArgumentException("Formato de reporte desconocido: " + texto + " (pdf o xlsx).");
		}
	}

	/** Parámetro de las plantillas: true al exportar a Excel (sin firmas ni saltos de página). */
	public static final String PARA_EXCEL = "PARA_EXCEL";

	private final Map<String, JasperReport> compilados = new ConcurrentHashMap<>();

	public byte[] generar(String plantilla, Formato formato, Map<String, Object> parametros, Collection<?> filas, String hojaExcel) {
		Map<String, Object> p = new HashMap<>(parametros);
		p.put(PARA_EXCEL, formato == Formato.XLSX);
		// En Excel una sola hoja continua: encabezado una vez, sin cortes de página.
		if (formato == Formato.XLSX) p.put(JRParameter.IS_IGNORE_PAGINATION, Boolean.TRUE);
		try {
			JasperPrint impreso = JasperFillManager.fillReport(compilada(plantilla), p, new JRBeanCollectionDataSource(filas));
			return formato == Formato.PDF ? JasperExportManager.exportReportToPdf(impreso) : xlsx(impreso, hojaExcel);
		} catch (JRException e) {
			throw new IllegalStateException("No se pudo generar el reporte " + plantilla + ": " + e.getMessage(), e);
		}
	}

	private JasperReport compilada(String plantilla) {
		return compilados.computeIfAbsent(plantilla, n -> {
			try (InputStream in = new ClassPathResource("reportes/" + n + ".jrxml").getInputStream()) {
				return JasperCompileManager.compileReport(in);
			} catch (Exception e) {
				throw new IllegalStateException("No se pudo compilar la plantilla reportes/" + n + ".jrxml: " + e.getMessage(), e);
			}
		});
	}

	private static byte[] xlsx(JasperPrint impreso, String hoja) throws JRException {
		ByteArrayOutputStream salida = new ByteArrayOutputStream();
		JRXlsxExporter exportador = new JRXlsxExporter();
		exportador.setExporterInput(new SimpleExporterInput(impreso));
		exportador.setExporterOutput(new SimpleOutputStreamExporterOutput(salida));
		SimpleXlsxReportConfiguration conf = new SimpleXlsxReportConfiguration();
		conf.setOnePagePerSheet(false);
		conf.setDetectCellType(true);
		conf.setRemoveEmptySpaceBetweenRows(true);
		conf.setRemoveEmptySpaceBetweenColumns(true);
		conf.setWhitePageBackground(false);
		conf.setCollapseRowSpan(true);
		if (hoja != null) conf.setSheetNames(new String[] { hoja });
		exportador.setConfiguration(conf);
		exportador.exportReport();
		return salida.toByteArray();
	}
}
