package com.checador.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.checador.DAO.ConfiguracionDAO;
import com.checador.DAO.MarcasDAO;
import com.checador.DAO.PersonalDAO;
import com.checador.DAO.RelojesDAO;
import com.checador.POJO.Checada;
import com.checador.POJO.Empresa;
import com.checador.POJO.FilaAcuerdo;
import com.checador.POJO.FilaJornadaSemanal;
import com.checador.POJO.FilaRegistroJornada;
import com.checador.POJO.Personal;
import com.checador.POJO.Reloj;
import com.checador.POJO.ReporteJornadaRequest;
import com.checador.POJO.ReporteJornadaRequest.DiaJornada;
import com.checador.POJO.ReporteSemanalRequest;
import com.checador.POJO.ReporteSemanalRequest.SemanaPersona;
import com.checador.service.GeneradorReportes.Formato;
import com.checador.util.Validar;

@Service
public class LogicaReportes implements ReportesService {

	/** Un trimestre: alcanza para una quincena, un mes o lo que pida un inspector sin generar archivos enormes. */
	static final int MAX_DIAS = 93;

	private static final DateTimeFormatter DMA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
	private static final DateTimeFormatter GENERADO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
	private static final String[] DIAS = { "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom" };
	private static final String[] MESES = { "enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre",
			"octubre", "noviembre", "diciembre" };

	/** Mismas etiquetas que src/composables/estados.js del front. */
	private static final Map<String, String> ESTADOS = Map.ofEntries(Map.entry("OK", "A tiempo"), Map.entry("RETARDO", "Retardo"),
			Map.entry("FALTA", "Falta"), Map.entry("INCOMPLETO", "Incompleto"), Map.entry("EN_CURSO", "En turno"),
			Map.entry("PENDIENTE", "Por llegar"), Map.entry("PROGRAMADO", "Programado"), Map.entry("PERMISO", "Permiso"),
			Map.entry("DESCANSO", "Descanso"), Map.entry("FESTIVO", "Festivo"), Map.entry("FESTIVO_LABORADO", "Laboró festivo"),
			Map.entry("DESCANSO_LABORADO", "Laboró descanso"));

	/** Estado de la checada en el equipo (ATTLOG): entrada, salida, salida/regreso de descanso, entrada/salida de extra. */
	private static final Map<Integer, String> TIPO_CHECADA = Map.of(0, "E", 1, "S", 2, "SD", 3, "RD", 4, "EE", 5, "SE");
	private static final Map<String, String> VERIFICA = Map.of("ROSTRO", "R", "PALMA", "P", "HUELLA", "H", "TARJETA", "T", "CONTRASENA", "C");

	static final String LEYENDA = "Checadas del equipo tal como se recibieron (el sistema no permite modificarlas): "
			+ "E entrada · S salida · SD salida a descanso · RD regreso de descanso · EE/SE entrada/salida de tiempo extra · "
			+ "R rostro · P palma · H huella · T tarjeta · C contraseña. Entrada, comida y salida son la lectura del sistema según el horario; "
			+ "(+1) = del día siguiente.";

	@Autowired GeneradorReportes generador;
	@Autowired ConfiguracionDAO configuracionDAO;
	@Autowired ConfiguracionService configuracionService;
	@Autowired PersonalDAO personalDAO;
	@Autowired MarcasDAO marcasDAO;
	@Autowired RelojesDAO relojesDAO;

	// ==================== REGISTRO DE JORNADA ====================
	@Override
	@Transactional(readOnly = true)
	public Archivo registroJornada(ReporteJornadaRequest r, Formato formato) {
		Validar.que(r != null && r.getDesde() != null && r.getHasta() != null, "Indica el periodo (desde y hasta).");
		Validar.que(!r.getHasta().isBefore(r.getDesde()), "La fecha final no puede ser anterior a la inicial.");
		Validar.que(!r.getHasta().isAfter(r.getDesde().plusDays(MAX_DIAS - 1)), "El periodo no puede pasar de " + MAX_DIAS + " días.");
		List<Personal> personas = personas(r.getPersonal_ids());
		Empresa empresa = empresaCon(false);

		Set<Integer> ids = personas.stream().map(Personal::getId).collect(Collectors.toSet());
		List<Checada> checadas = marcasDAO.checadas(r.getDesde().atStartOfDay(), r.getHasta().plusDays(1).atStartOfDay()).stream()
				.filter(c -> ids.contains(c.getPersonal_id())).toList();
		boolean variosRelojes = checadas.stream().map(Checada::getReloj_id).distinct().count() > 1;

		// persona → fecha → checadas de ese día de calendario
		Map<Integer, Map<String, List<Checada>>> porPersona = new HashMap<>();
		for (Checada c : checadas) {
			porPersona.computeIfAbsent(c.getPersonal_id(), k -> new TreeMap<>()).computeIfAbsent(c.getFecha(), k -> new ArrayList<>()).add(c);
		}
		Map<String, DiaJornada> dias = new HashMap<>();
		for (DiaJornada d : r.getDias() == null ? List.<DiaJornada>of() : r.getDias()) {
			if (d != null && d.getPersonal_id() != null && d.getFecha() != null && ids.contains(d.getPersonal_id())
					&& !d.getFecha().isBefore(r.getDesde()) && !d.getFecha().isAfter(r.getHasta())) {
				dias.put(d.getPersonal_id() + "|" + d.getFecha(), d);
			}
		}

		List<FilaRegistroJornada> filas = new ArrayList<>();
		for (Personal p : personas) {
			int antes = filas.size();
			Map<String, List<Checada>> suyas = porPersona.getOrDefault(p.getId(), Map.of());
			for (LocalDate f = r.getDesde(); !f.isAfter(r.getHasta()); f = f.plusDays(1)) {
				DiaJornada d = dias.get(p.getId() + "|" + f);
				List<Checada> delDia = suyas.getOrDefault(f.toString(), List.of());
				if (d == null && delDia.isEmpty()) continue; // ni lectura del motor ni checadas (p. ej. antes de su ingreso)
				filas.add(fila(p, f, d, delDia, variosRelojes));
			}
			if (filas.size() == antes) {
				FilaRegistroJornada vacia = fila(p, null, null, List.of(), false);
				vacia.setIncidencias("Sin checadas ni jornada registrada en el periodo.");
				filas.add(vacia);
			}
		}

		Map<String, Object> par = parametrosEmpresa(empresa);
		par.put("PERIODO", "Del " + r.getDesde().format(DMA) + " al " + r.getHasta().format(DMA));
		par.put("GENERADO", LocalDateTime.now().format(GENERADO));
		par.put("HUELLA", huella(checadas));
		par.put("LEYENDA", LEYENDA + (variosRelojes ? " #n = número de checador." : ""));
		byte[] bytes = generador.generar("registro_jornada", formato, par, filas, "Registro de jornada");
		String nombre = "registro-jornada_" + r.getDesde() + "_" + r.getHasta() + "." + formato.extension;
		return new Archivo(bytes, formato.tipo, nombre);
	}

	private static FilaRegistroJornada fila(Personal p, LocalDate f, DiaJornada d, List<Checada> delDia, boolean variosRelojes) {
		String estado = d == null ? null : d.getEstado();
		return FilaRegistroJornada.builder()
				.personaId(p.getId()).numero(p.getNumero()).nombre(p.getNombre()).puesto(p.getPuesto()).departamento(p.getDepartamento())
				.ingreso(p.getFecha_ingreso() == null ? null : p.getFecha_ingreso().format(DMA))
				.fecha(f == null ? null : DIAS[f.getDayOfWeek().getValue() - 1] + " " + f.format(DMA))
				.programado(d == null ? null : d.getProgramado())
				.entrada(d == null ? null : d.getEntrada())
				.comida(d == null ? null : d.getComida())
				.salida(d == null ? null : d.getSalida())
				.trabajadoMin(d == null || d.getTrabajado_min() == null ? 0 : Math.max(0, d.getTrabajado_min()))
				.trabajado(d == null || d.getTrabajado_min() == null || d.getTrabajado_min() <= 0 ? null : duracion(d.getTrabajado_min()))
				.estado(estado == null ? null : ESTADOS.getOrDefault(estado, estado))
				.incidencias(d == null ? null : Validar.limpio(d.getIncidencias()))
				.checadas(delDia.stream().map(c -> checada(c, variosRelojes)).collect(Collectors.joining("  ")))
				.falta("FALTA".equals(estado) ? 1 : 0)
				.retardo("RETARDO".equals(estado) ? 1 : 0)
				.build();
	}

	/** "05:28 E·R" (y "#2" si en el reporte hay checadas de más de un equipo). */
	static String checada(Checada c, boolean conReloj) {
		StringBuilder sb = new StringBuilder(c.getHora());
		String tipo = c.getEstado() == null ? null : TIPO_CHECADA.get(c.getEstado());
		String verifica = c.getVerificacion() == null ? null : VERIFICA.getOrDefault(c.getVerificacion(), c.getVerificacion());
		if (tipo != null || verifica != null) {
			sb.append(' ').append(tipo == null ? "" : tipo);
			if (verifica != null) sb.append(tipo == null ? "" : "·").append(verifica);
		}
		if (conReloj) sb.append(" #").append(c.getReloj_id());
		return sb.toString();
	}

	static String duracion(int min) {
		return String.format("%d:%02d", min / 60, min % 60);
	}

	/**
	 * Huella SHA-256 de las checadas incluidas (persona, fecha, hora, equipo, tipo y verificación). Si más adelante se
	 * genera el mismo reporte y sale la misma huella, las checadas no cambiaron.
	 */
	static String huella(List<Checada> checadas) {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			for (Checada c : checadas) {
				md.update((c.getPersonal_id() + "|" + c.getFecha() + "|" + c.getHora() + "|" + c.getReloj_id() + "|" + c.getEstado() + "|"
						+ c.getVerificacion() + "\n").getBytes(StandardCharsets.UTF_8));
			}
			String hex = HexFormat.of().withUpperCase().formatHex(md.digest()).substring(0, 20);
			return String.join("-", hex.substring(0, 5), hex.substring(5, 10), hex.substring(10, 15), hex.substring(15, 20));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	// ==================== JORNADA SEMANAL Y TIEMPO EXTRA ====================
	private static final DateTimeFormatter DM = DateTimeFormatter.ofPattern("dd/MM");
	private static final DateTimeFormatter DMA_CORTA = DateTimeFormatter.ofPattern("dd/MM/yy");

	static final String COLUMNAS_SEMANAL = "Tope: horas de la semana según la jornada (art. 61 y criterio de Reglas). "
			+ "Autorizado: extra que se autorizó. Máx. diario: lo que pasa la jornada máxima del día de su tipo de jornada. "
			+ "Por tope: lo que pasa el tope semanal. Pagable = autorizado + máx. diario + por tope; se divide en dobles y triples (arts. 67 y 68). "
			+ "Sin autorizar: tiempo de más que no se paga como extra (llegó antes o se quedó sin autorización). "
			+ "Alertas: lo que pasa los máximos de extra de ley (arts. 66 y 68; los topes de cada año van abajo).";

	@Override
	@Transactional(readOnly = true)
	public Archivo jornadaSemanal(ReporteSemanalRequest r, Formato formato) {
		Validar.que(r != null && r.getDesde() != null && r.getHasta() != null, "Indica el periodo (desde y hasta).");
		Validar.que(!r.getHasta().isBefore(r.getDesde()), "La fecha final no puede ser anterior a la inicial.");
		Validar.que(!r.getHasta().isAfter(r.getDesde().plusDays(MAX_DIAS - 1)), "El periodo no puede pasar de " + MAX_DIAS + " días.");
		List<Personal> personas = personas(r.getPersonal_ids());
		Empresa empresa = empresaCon(false);
		Set<Integer> ids = personas.stream().map(Personal::getId).collect(Collectors.toSet());

		// Semanas válidas: de una persona pedida, de 7 días y que toquen el periodo. Una por persona e inicio.
		Map<Integer, Map<LocalDate, SemanaPersona>> porPersona = new HashMap<>();
		for (SemanaPersona s : r.getSemanas() == null ? List.<SemanaPersona>of() : r.getSemanas()) {
			if (s == null || s.getPersonal_id() == null || s.getInicio() == null || s.getFin() == null || !ids.contains(s.getPersonal_id())) continue;
			Validar.que(s.getFin().equals(s.getInicio().plusDays(6)), "Cada semana debe ser de 7 días (" + s.getInicio() + ").");
			if (s.getFin().isBefore(r.getDesde()) || s.getInicio().isAfter(r.getHasta())) continue;
			porPersona.computeIfAbsent(s.getPersonal_id(), k -> new TreeMap<>()).put(s.getInicio(), s);
		}
		LocalDate primera = porPersona.values().stream().flatMap(m -> m.keySet().stream()).min(LocalDate::compareTo).orElse(r.getDesde());
		LocalDate ultima = porPersona.values().stream().flatMap(m -> m.values().stream()).map(SemanaPersona::getFin).max(LocalDate::compareTo)
				.orElse(r.getHasta());

		List<FilaJornadaSemanal> filas = new ArrayList<>();
		boolean hayEnCurso = false;
		for (Personal p : personas) {
			List<SemanaPersona> suyas = new ArrayList<>(porPersona.getOrDefault(p.getId(), Map.of()).values());
			String totales = totalesSemanal(suyas);
			if (suyas.isEmpty()) {
				filas.add(filaSemanal(p, null, totales));
				continue;
			}
			for (SemanaPersona s : suyas) {
				hayEnCurso |= Boolean.TRUE.equals(s.getEn_curso());
				filas.add(filaSemanal(p, s, totales));
			}
		}

		// Huella de las checadas en que se basa el cálculo (mismas semanas), igual que en el registro de jornada.
		List<Checada> checadas = marcasDAO.checadas(primera.atStartOfDay(), ultima.plusDays(1).atStartOfDay()).stream()
				.filter(c -> ids.contains(c.getPersonal_id())).toList();

		Map<String, Object> par = parametrosEmpresa(empresa);
		par.put("PERIODO", "Semanas del " + primera.format(DMA) + " al " + ultima.format(DMA));
		par.put("GENERADO", LocalDateTime.now().format(GENERADO));
		par.put("HUELLA", huella(checadas));
		par.put("COLUMNAS", COLUMNAS_SEMANAL);
		String notas = Validar.limpio(r.getNotas());
		par.put("NOTAS", notas == null ? null : notas.length() > 2000 ? notas.substring(0, 2000) : notas);
		par.put("EN_CURSO", hayEnCurso ? "* Semana en curso: las cifras son parciales hasta que termine." : null);
		byte[] bytes = generador.generar("jornada_semanal", formato, par, filas, "Jornada semanal");
		String nombre = "jornada-semanal_" + primera + "_" + ultima + "." + formato.extension;
		return new Archivo(bytes, formato.tipo, nombre);
	}

	private static FilaJornadaSemanal filaSemanal(Personal p, SemanaPersona s, String totales) {
		FilaJornadaSemanal.FilaJornadaSemanalBuilder b = FilaJornadaSemanal.builder()
				.personaId(p.getId()).numero(p.getNumero()).nombre(p.getNombre()).puesto(Validar.limpio(p.getPuesto()))
				.departamento(Validar.limpio(p.getDepartamento())).totales(totales);
		if (s == null) return b.alertas("Sin semanas en el periodo (fecha de ingreso posterior).").build();
		String alertas = Validar.limpio(s.getAlertas());
		return b
				.semana((s.getNumero() == null ? "" : s.getNumero() + " · ") + s.getInicio().format(DM) + "–" + s.getFin().format(DMA_CORTA)
						+ (Boolean.TRUE.equals(s.getEn_curso()) ? " *" : ""))
				.jornada(Validar.limpio(s.getTipo_jornada()))
				.tope(horas(s.getTope_min(), true))
				.programado(horas(s.getProgramado_min(), true))
				.trabajado(horas(s.getTrabajado_min(), true))
				.autorizado(horas(s.getExtra_autorizado_min(), false))
				.maxDiario(horas(s.getExtra_max_diario_min(), false))
				.porTope(horas(s.getExtra_tope_min(), false))
				.pagable(horas(s.getExtra_pagable_min(), false))
				.dobles(horas(s.getDobles_min(), false))
				.triples(horas(s.getTriples_min(), false))
				.sinAutorizar(horas(s.getExtra_no_autorizado_min(), false))
				.diasExtra(s.getDias_con_extra() == null || s.getDias_con_extra() <= 0 ? null : String.valueOf(s.getDias_con_extra()))
				.alertas(alertas)
				.conAlerta(alertas == null ? 0 : 1)
				.build();
	}

	/** "h:mm"; los ceros se dejan en blanco salvo en las columnas de jornada (conCero). */
	private static String horas(Integer min, boolean conCero) {
		if (min == null) return null;
		if (min <= 0) return conCero ? "0:00" : null;
		return duracion(min);
	}

	private static String totalesSemanal(List<SemanaPersona> semanas) {
		if (semanas.isEmpty()) return null;
		int trabajado = 0, pagable = 0, dobles = 0, triples = 0, sinAutorizar = 0, conAlerta = 0;
		for (SemanaPersona s : semanas) {
			trabajado += pos(s.getTrabajado_min());
			pagable += pos(s.getExtra_pagable_min());
			dobles += pos(s.getDobles_min());
			triples += pos(s.getTriples_min());
			sinAutorizar += pos(s.getExtra_no_autorizado_min());
			if (Validar.limpio(s.getAlertas()) != null) conAlerta++;
		}
		return "Semanas: " + semanas.size() + "     Trabajado: " + duracion(trabajado) + "     Extra pagable: " + duracion(pagable)
				+ " (dobles " + duracion(dobles) + ", triples " + duracion(triples) + ")     Sin autorizar: " + duracion(sinAutorizar)
				+ "     Semanas con alerta: " + conAlerta;
	}

	private static int pos(Integer v) {
		return v == null ? 0 : Math.max(0, v);
	}

	// ==================== ACUERDO DEL REGISTRO ====================
	@Override
	@Transactional(readOnly = true)
	public Archivo acuerdoRegistro(List<Integer> personalIds, LocalDate fecha) {
		List<Personal> personas = personas(personalIds);
		Empresa empresa = empresaCon(true);
		LocalDate dia = fecha == null ? LocalDate.now() : fecha;

		List<FilaAcuerdo> filas = personas.stream()
				.map(p -> new FilaAcuerdo(p.getId(), p.getNumero(), p.getNombre(), Validar.limpio(p.getPuesto()), Validar.limpio(p.getDepartamento()),
						p.getFecha_ingreso() == null ? null : p.getFecha_ingreso().format(DMA)))
				.toList();
		Map<String, Object> par = parametrosEmpresa(empresa);
		par.put("FECHA_TEXTO", dia.getDayOfMonth() + " de " + MESES[dia.getMonthValue() - 1] + " de " + dia.getYear());
		par.put("EQUIPO", equipo());
		par.put("CHECA_COMIDA", !Boolean.FALSE.equals(configuracionService.reglas().get("registrarComida")));
		byte[] bytes = generador.generar("acuerdo_registro", Formato.PDF, par, filas, null);
		String nombre = personas.size() == 1 ? "acuerdo-registro_" + personas.get(0).getNumero() + ".pdf" : "acuerdo-registro.pdf";
		return new Archivo(bytes, Formato.PDF.tipo, nombre);
	}

	/** "ZKTeco SenseFace M2F Pro LR" (modelos de los checadores activos) o, si no se capturaron, un nombre genérico. */
	private String equipo() {
		Set<String> modelos = new LinkedHashSet<>();
		for (Reloj r : relojesDAO.listar()) {
			if (Boolean.TRUE.equals(r.getActivo())) {
				String m = Validar.limpio(r.getModelo());
				if (m != null) modelos.add(m);
			}
		}
		return modelos.isEmpty() ? "checador biométrico" : "checador biométrico " + String.join(" / ", modelos);
	}

	// ==================== COMUNES ====================
	/** Personas pedidas, en orden de número; todas deben existir. */
	private List<Personal> personas(List<Integer> ids) {
		Validar.que(ids != null && !ids.isEmpty(), "Elige al menos una persona.");
		Validar.que(ids.size() <= 500, "Son demasiadas personas para un solo reporte.");
		Map<Integer, Personal> todas = personalDAO.listar().stream().collect(Collectors.toMap(Personal::getId, Function.identity()));
		List<Personal> lista = new ArrayList<>();
		for (Integer id : new LinkedHashSet<>(ids)) {
			Personal p = todas.get(id);
			Validar.que(p != null, "No existe la persona " + id + ".");
			lista.add(p);
		}
		lista.sort((a, b) -> compararNumero(a.getNumero(), b.getNumero()));
		return lista;
	}

	/** Números del checador ("7", "101") en orden numérico si se puede. */
	private static int compararNumero(String a, String b) {
		try {
			return Long.compare(Long.parseLong(a), Long.parseLong(b));
		} catch (NumberFormatException e) {
			return Objects.toString(a, "").compareTo(Objects.toString(b, ""));
		}
	}

	private Empresa empresaCon(boolean paraAcuerdo) {
		Empresa e = configuracionDAO.empresa();
		Validar.que(Validar.limpio(e.getRazon_social()) != null,
				"Captura los datos de la empresa (razón social) en Reportes antes de generar el reporte.");
		if (paraAcuerdo) {
			Validar.que(Validar.limpio(e.getDomicilio()) != null && Validar.limpio(e.getCiudad()) != null
					&& Validar.limpio(e.getRepresentante()) != null,
					"Para el acuerdo faltan datos de la empresa: domicilio, ciudad y quién firma por el patrón.");
		}
		return e;
	}

	private static Map<String, Object> parametrosEmpresa(Empresa e) {
		Map<String, Object> p = new LinkedHashMap<>();
		p.put("EMPRESA", e.getRazon_social());
		p.put("RFC", e.getRfc());
		p.put("REG_PATRONAL", e.getRegistro_patronal());
		p.put("DOMICILIO", e.getDomicilio());
		p.put("CIUDAD", e.getCiudad());
		p.put("REPRESENTANTE", e.getRepresentante());
		p.put("CARGO", e.getCargo_representante());
		return p;
	}
}
