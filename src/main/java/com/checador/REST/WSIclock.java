package com.checador.REST;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.checador.POJO.Reloj;
import com.checador.service.ChecadasService;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Recolector del protocolo push (ADMS / "Cloud Server") de ZKTeco. En el equipo: Comunicación › Servidor en la nube
 * (ADMS), dirección = IP de este servidor y puerto = server.port. El equipo se identifica con su número de serie (SN),
 * que debe estar capturado en Checadores.
 *
 * GET  /iclock/cdata?SN=...&options=all  → configuración de envío
 * POST /iclock/cdata?SN=...&table=ATTLOG → checadas (una por línea)
 * GET  /iclock/getrequest?SN=...         → comandos pendientes (ninguno)
 * POST /iclock/devicecmd?SN=...          → resultado de comandos
 * otra /iclock/*                         → OK y aviso en el log (firmwares con rutas nuevas)
 *
 * Los parámetros se leen de la URL a mano y el cuerpo directo del stream: algunos firmwares mandan
 * Content-Type de formulario y el contenedor se comería el cuerpo al leer parámetros.
 */
@Hidden
@RestController
@RequestMapping(value = "/iclock", produces = MediaType.TEXT_PLAIN_VALUE)
public class WSIclock {

	private static final Log bitacora = LogFactory.getLog(WSIclock.class);

	@Autowired ChecadasService checadasService;

	/** Zona horaria que se le indica al equipo (horas respecto a UTC). */
	@Value("${checador.adms.zona-horaria:-6}")
	int zonaHoraria;

	@GetMapping("/cdata")
	public ResponseEntity<String> inicio(HttpServletRequest req) {
		Map<String, String> q = parametros(req);
		Optional<Reloj> reloj = checadasService.relojAdms(q.get("SN"), req.getRemoteAddr());
		if (reloj.isEmpty()) return desconocido();
		String sn = reloj.get().getSerie();
		String opciones = String.join("\n",
				"GET OPTION FROM: " + sn,
				"ATTLOGStamp=None",
				"OPERLOGStamp=9999",
				"ATTPHOTOStamp=None",
				"ErrorDelay=30",
				"Delay=10",
				"TransTimes=00:00;14:05",
				"TransInterval=1",
				"TransFlag=TransData AttLog",
				"TimeZone=" + zonaHoraria,
				"Realtime=1",
				"Encrypt=None");
		return ResponseEntity.ok(opciones + "\n");
	}

	@PostMapping("/cdata")
	public ResponseEntity<String> datos(HttpServletRequest req) throws IOException {
		String cuerpo = new String(req.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		Map<String, String> q = parametros(req);
		Optional<Reloj> reloj = checadasService.relojAdms(q.get("SN"), req.getRemoteAddr());
		if (reloj.isEmpty()) return desconocido();
		String tabla = q.getOrDefault("table", "");
		if ("ATTLOG".equalsIgnoreCase(tabla)) {
			int n = checadasService.registrarAttlog(reloj.get(), cuerpo);
			return ResponseEntity.ok("OK: " + n + "\n");
		}
		// OPERLOG, ATTPHOTO, BIODATA, USERINFO...: se aceptan para que el equipo no los reintente.
		bitacora.debug("SN " + reloj.get().getSerie() + " envió tabla " + tabla + " (se ignora)");
		return ResponseEntity.ok("OK\n");
	}

	@GetMapping("/getrequest")
	public ResponseEntity<String> comandos(HttpServletRequest req) {
		Map<String, String> q = parametros(req);
		if (checadasService.relojAdms(q.get("SN"), req.getRemoteAddr()).isEmpty()) return desconocido();
		return ResponseEntity.ok("OK\n");
	}

	@PostMapping("/devicecmd")
	public ResponseEntity<String> resultadoComando(HttpServletRequest req) throws IOException {
		req.getInputStream().readAllBytes();
		return ResponseEntity.ok("OK\n");
	}

	/**
	 * Cualquier otra ruta /iclock/* (registry, push, ping, querydata... de firmwares con push más nuevo): se contesta OK
	 * para que el equipo no se quede reintentando y se anota en el log. Si aparece aquí, revisa el diagnóstico ADMS
	 * (checador.adms.diagnostico) para ver qué manda ese firmware.
	 */
	@RequestMapping("/**")
	public ResponseEntity<String> otraRuta(HttpServletRequest req) throws IOException {
		req.getInputStream().readAllBytes();
		String qs = req.getQueryString();
		bitacora.warn("Ruta ADMS no atendida: " + req.getMethod() + " " + req.getRequestURI() + (qs == null ? "" : "?" + qs)
				+ " desde " + req.getRemoteAddr());
		return ResponseEntity.ok("OK\n");
	}

	/** El equipo conserva sus checadas y las reenvía cuando se le dé de alta. */
	private static ResponseEntity<String> desconocido() {
		return ResponseEntity.status(HttpStatus.FORBIDDEN).body("UNKNOWN DEVICE\n");
	}

	private static Map<String, String> parametros(HttpServletRequest req) {
		Map<String, String> m = new HashMap<>();
		String qs = req.getQueryString();
		if (qs == null) return m;
		for (String par : qs.split("&")) {
			int i = par.indexOf('=');
			String k = i < 0 ? par : par.substring(0, i);
			String v = i < 0 ? "" : par.substring(i + 1);
			m.put(URLDecoder.decode(k, StandardCharsets.UTF_8), URLDecoder.decode(v, StandardCharsets.UTF_8));
		}
		return m;
	}
}
