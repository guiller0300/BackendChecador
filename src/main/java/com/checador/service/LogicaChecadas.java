package com.checador.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.checador.DAO.MarcasDAO;
import com.checador.DAO.PersonalDAO;
import com.checador.DAO.RelojesDAO;
import com.checador.POJO.Checada;
import com.checador.POJO.Marca;
import com.checador.POJO.Reloj;
import com.checador.util.Validar;

@Service
public class LogicaChecadas implements ChecadasService {

	private static final Log bitacora = LogFactory.getLog(LogicaChecadas.class);
	private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

	@Autowired MarcasDAO marcasDAO;
	@Autowired RelojesDAO relojesDAO;
	@Autowired PersonalDAO personalDAO;

	/** Da de alta sola un checador desconocido que se reporte por ADMS (útil al instalar; apágalo después). */
	@Value("${checador.adms.auto-registrar:false}")
	boolean autoRegistrar;

	@Override
	public List<Checada> checadas(LocalDate desde, LocalDate hasta) {
		Validar.que(desde != null && hasta != null && !hasta.isBefore(desde), "Rango de fechas inválido.");
		Validar.que(!hasta.isAfter(desde.plusDays(400)), "El rango de checadas no puede pasar de 400 días.");
		return marcasDAO.checadas(desde.atStartOfDay(), hasta.plusDays(1).atStartOfDay());
	}

	@Override
	@Transactional
	public Optional<Reloj> relojAdms(String serie, String ipRemota) {
		String sn = Validar.limpio(serie);
		if (sn == null) return Optional.empty();
		Optional<Reloj> r = relojesDAO.buscarPorSerie(sn);
		if (r.isEmpty()) {
			if (!autoRegistrar) {
				bitacora.warn("Checador desconocido por ADMS: SN=" + sn + " desde " + ipRemota
						+ ". Dalo de alta en Checadores con ese número de serie.");
				return Optional.empty();
			}
			Reloj nuevo = new Reloj(null, "Checador " + sn, null, "ZKTeco", sn, ipRemota, 4370, "ADMS", "ACCESO", true, null);
			nuevo.setId(relojesDAO.crear(nuevo));
			bitacora.info("Checador SN=" + sn + " dado de alta automáticamente (id " + nuevo.getId() + ").");
			r = Optional.of(nuevo);
		}
		if (!Boolean.TRUE.equals(r.get().getActivo())) {
			bitacora.warn("Checador SN=" + sn + " está inactivo; no se reciben sus checadas.");
			return Optional.empty();
		}
		relojesDAO.registrarConexion(r.get().getId(), ipRemota);
		return r;
	}

	@Override
	@Transactional
	public int registrarAttlog(Reloj reloj, String cuerpo) {
		if (cuerpo == null || cuerpo.isBlank()) return 0;
		Map<String, Integer> idsPorNumero = personalDAO.idsPorNumero();
		int leidas = 0, nuevas = 0;
		for (String linea : cuerpo.split("\\r?\\n")) {
			Marca m = parsearAttlog(linea);
			if (m == null) {
				if (!linea.isBlank()) bitacora.warn("Línea ATTLOG no reconocida (SN " + reloj.getSerie() + "): " + linea);
				continue;
			}
			m.setReloj_id(reloj.getId());
			m.setPersonal_id(idsPorNumero.get(m.getNumero_empleado()));
			leidas++;
			if (marcasDAO.insertar(m)) nuevas++;
		}
		if (leidas > 0) bitacora.info("SN " + reloj.getSerie() + ": " + leidas + " checada(s) recibidas, " + nuevas + " nueva(s).");
		return leidas;
	}

	@Override
	public boolean registrar(Marca m) {
		return marcasDAO.insertar(m);
	}

	/**
	 * Línea ATTLOG del protocolo push de ZKTeco, separada por tabuladores:
	 * PIN, "YYYY-MM-DD HH:MM:SS", estado, modo de verificación, workcode, ...
	 */
	static Marca parsearAttlog(String linea) {
		if (linea == null || linea.isBlank()) return null;
		String[] c = linea.trim().split("\t");
		String pin, fechaHora;
		String estado = null, verifica = null;
		if (c.length >= 2) {
			pin = c[0].trim();
			fechaHora = c[1].trim();
			if (c.length > 2) estado = c[2].trim();
			if (c.length > 3) verifica = c[3].trim();
		} else {
			// Algunos firmwares separan con espacios: PIN FECHA HORA ESTADO VERIFICA
			String[] e = linea.trim().split("\\s+");
			if (e.length < 3) return null;
			pin = e[0];
			fechaHora = e[1] + " " + e[2];
			if (e.length > 3) estado = e[3];
			if (e.length > 4) verifica = e[4];
		}
		if (pin.isEmpty() || pin.length() > 10) return null;
		LocalDateTime fh;
		try {
			fh = LocalDateTime.parse(fechaHora, FECHA_HORA);
		} catch (DateTimeParseException ex) {
			return null;
		}
		Marca m = new Marca();
		m.setNumero_empleado(pin);
		m.setFecha_hora(fh);
		m.setEstado(entero(estado));
		m.setVerificacion(verificacion(entero(verifica)));
		return m;
	}

	private static Integer entero(String s) {
		try {
			return s == null || s.isEmpty() ? null : Integer.valueOf(s);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	/** Modo de verificación del push de ZKTeco. Confirmar en sitio con el SenseFace (ver DISENO.md §7). */
	static String verificacion(Integer codigo) {
		if (codigo == null) return null;
		return switch (codigo) {
			case 0 -> "CONTRASENA";
			case 1 -> "HUELLA";
			case 2, 4 -> "TARJETA";
			case 15 -> "ROSTRO";
			case 25 -> "PALMA";
			default -> "V" + codigo;
		};
	}
}
