package com.checador.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Bitácora de diagnóstico del push ADMS: guarda en un archivo todo lo que manda el checador a /iclock/* y lo que se le
 * contesta. Sirve en la instalación para ver qué rutas usa el firmware, el formato real de las líneas ATTLOG y los
 * códigos de verificación. Se activa con checador.adms.diagnostico=true; apágalo cuando el equipo ya esté funcionando.
 *
 * No guarda plantillas biométricas ni fotos (tablas BIODATA, ATTPHOTO, USERPIC...): de esas solo anota el tamaño.
 */
@Configuration
public class DiagnosticoAdms {

	@Bean
	@ConditionalOnProperty(name = "checador.adms.diagnostico", havingValue = "true")
	FilterRegistrationBean<Filtro> filtroDiagnosticoAdms(
			@Value("${checador.adms.diagnostico-archivo:logs/adms-diagnostico.log}") String archivo) {
		FilterRegistrationBean<Filtro> reg = new FilterRegistrationBean<>(new Filtro(Path.of(archivo)));
		reg.addUrlPatterns("/iclock/*");
		reg.setName("diagnosticoAdms");
		return reg;
	}

	static class Filtro extends OncePerRequestFilter {

		private static final Log bitacora = LogFactory.getLog(DiagnosticoAdms.class);
		private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
		private static final int MAX_CUERPO = 8 * 1024;
		private static final long MAX_ARCHIVO = 10L * 1024 * 1024;
		private static final Pattern TABLA = Pattern.compile("(?:^|&)table=([^&]*)", Pattern.CASE_INSENSITIVE);
		/** Tablas con biometría o imágenes: no se escriben en la bitácora. */
		private static final Set<String> SIN_CONTENIDO = Set.of("BIODATA", "ATTPHOTO", "USERPIC", "BIOPHOTO", "FINGERTMP", "FACE");

		private final Path archivo;

		Filtro(Path archivo) {
			this.archivo = archivo;
			bitacora.info("Diagnóstico ADMS activo: " + archivo.toAbsolutePath());
		}

		@Override
		protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
				throws ServletException, IOException {
			ContentCachingRequestWrapper req = new ContentCachingRequestWrapper(request, MAX_CUERPO);
			ContentCachingResponseWrapper resp = new ContentCachingResponseWrapper(response);
			try {
				chain.doFilter(req, resp);
			} finally {
				try {
					escribir(req, resp);
				} catch (RuntimeException | IOException e) {
					bitacora.warn("No se pudo escribir el diagnóstico ADMS: " + e.getMessage());
				}
				resp.copyBodyToResponse();
			}
		}

		private void escribir(ContentCachingRequestWrapper req, ContentCachingResponseWrapper resp) throws IOException {
			String qs = req.getQueryString();
			StringBuilder sb = new StringBuilder()
					.append(LocalDateTime.now().format(FECHA_HORA)).append("  ")
					.append(req.getRemoteAddr()).append("  ")
					.append(req.getMethod()).append(' ').append(req.getRequestURI())
					.append(qs == null ? "" : "?" + qs)
					.append("  -> ").append(resp.getStatus()).append('\n');
			String agente = req.getHeader("User-Agent");
			if (agente != null) sb.append("  User-Agent: ").append(agente).append('\n');
			if (req.getContentType() != null) sb.append("  Content-Type: ").append(req.getContentType()).append('\n');

			byte[] entrada = req.getContentAsByteArray();
			if (entrada.length > 0) {
				String tabla = tabla(qs);
				if (tabla != null && SIN_CONTENIDO.contains(tabla.toUpperCase())) {
					sb.append("  > (").append(entrada.length).append(" bytes de ").append(tabla).append(", no se guardan)\n");
				} else {
					sangrar(sb, "  > ", new String(entrada, StandardCharsets.UTF_8), req.getContentLength() > MAX_CUERPO);
				}
			}
			byte[] salida = resp.getContentAsByteArray();
			if (salida.length > 0) sangrar(sb, "  < ", new String(salida, StandardCharsets.UTF_8), false);
			sb.append('\n');

			synchronized (this) {
				if (archivo.getParent() != null) Files.createDirectories(archivo.getParent());
				if (Files.exists(archivo) && Files.size(archivo) > MAX_ARCHIVO) {
					Files.move(archivo, archivo.resolveSibling(archivo.getFileName() + ".1"), StandardCopyOption.REPLACE_EXISTING);
				}
				Files.writeString(archivo, sb, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
			}
		}

		private static String tabla(String qs) {
			if (qs == null) return null;
			Matcher m = TABLA.matcher(qs);
			return m.find() ? m.group(1) : null;
		}

		/** Escribe cada línea con su prefijo; los tabuladores se ven como ⇥ para distinguirlos de espacios. */
		private static void sangrar(StringBuilder sb, String prefijo, String texto, boolean recortado) {
			for (String linea : texto.split("\\r?\\n")) {
				sb.append(prefijo).append(linea.replace("\t", "⇥")).append('\n');
			}
			if (recortado) sb.append(prefijo).append("... (recortado a ").append(MAX_CUERPO).append(" bytes)\n");
		}
	}
}
