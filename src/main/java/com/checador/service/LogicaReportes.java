package com.checador.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.HashMap;
import java.util.HashSet;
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
import com.checador.DAO.PermisosDAO;
import com.checador.DAO.PersonalDAO;
import com.checador.DAO.RelojesDAO;
import com.checador.POJO.Checada;
import com.checador.POJO.Empresa;
import com.checador.POJO.FilaAcuerdo;
import com.checador.POJO.FilaDescansoFestivo;
import com.checador.POJO.FilaFaltaPermiso;
import com.checador.POJO.FilaIncidenciaNomina;
import com.checador.POJO.FilaVacaciones;
import com.checador.POJO.ConceptoPermiso;
import com.checador.POJO.Permiso;
import com.checador.POJO.SaldoVacaciones;
import com.checador.POJO.FilaJornadaSemanal;
import com.checador.POJO.FilaRegistroJornada;
import com.checador.POJO.Personal;
import com.checador.POJO.Reloj;
import com.checador.POJO.ReporteDescansosRequest;
import com.checador.POJO.ReporteDescansosRequest.DiaDescanso;
import com.checador.POJO.ReporteFaltasRequest;
import com.checador.POJO.ReporteFaltasRequest.Incidencia;
import com.checador.POJO.ReporteNominaRequest;
import com.checador.POJO.ReporteNominaRequest.PersonaNomina;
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
			+ "R rostro · P palma · H huella · T tarjeta · C contraseña. ";

	/** Leyenda del pie según si la empresa checa la comida (regla registrarComida). */
	static String leyenda(boolean checaComida, boolean variosRelojes) {
		return LEYENDA
				+ (checaComida ? "Entrada, comida y salida son la lectura del sistema según el horario; "
						: "La comida no se checa (así lo acordó la empresa): se toma la del horario. Entrada y salida son la lectura del sistema; ")
				+ "(+1) = del día siguiente." + (variosRelojes ? " #n = número de checador." : "");
	}

	private boolean checaComida() {
		return !Boolean.FALSE.equals(configuracionService.reglas().get("registrarComida"));
	}

	@Autowired GeneradorReportes generador;
	@Autowired ConfiguracionDAO configuracionDAO;
	@Autowired ConfiguracionService configuracionService;
	@Autowired PersonalDAO personalDAO;
	@Autowired MarcasDAO marcasDAO;
	@Autowired RelojesDAO relojesDAO;
	@Autowired PermisosDAO permisosDAO;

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
		par.put("LEYENDA", leyenda(checaComida(), variosRelojes));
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

	// ==================== DESCANSOS, DOMINGOS Y FESTIVOS ====================
	static final String NOTA_DESCANSOS = "Prima dominical: 25% más sobre el salario de los días ordinarios si se trabaja en domingo (art. 71). "
			+ "Descanso trabajado: además del salario del descanso, salario doble por el servicio (art. 73). "
			+ "Festivo (art. 74): se descansa con goce de sueldo; si se trabaja, salario doble además del salario del día (art. 75). "
			+ "Por cada seis días de trabajo corresponde al menos un día de descanso con goce de salario (art. 69). "
			+ "El importe lo calcula nómina con el salario de cada persona.";

	@Override
	@Transactional(readOnly = true)
	public Archivo descansosFestivos(ReporteDescansosRequest r, Formato formato) {
		Validar.que(r != null && r.getDesde() != null && r.getHasta() != null, "Indica el periodo (desde y hasta).");
		Validar.que(!r.getHasta().isBefore(r.getDesde()), "La fecha final no puede ser anterior a la inicial.");
		Validar.que(!r.getHasta().isAfter(r.getDesde().plusDays(MAX_DIAS - 1)), "El periodo no puede pasar de " + MAX_DIAS + " días.");
		List<Personal> personas = personas(r.getPersonal_ids());
		Empresa empresa = empresaCon(false);
		Set<Integer> ids = personas.stream().map(Personal::getId).collect(Collectors.toSet());

		// persona → fecha → día que mandó el front (solo los del periodo y de las personas pedidas)
		Map<Integer, Map<LocalDate, DiaDescanso>> porPersona = new HashMap<>();
		for (DiaDescanso d : r.getDias() == null ? List.<DiaDescanso>of() : r.getDias()) {
			if (d == null || d.getPersonal_id() == null || d.getFecha() == null || !ids.contains(d.getPersonal_id())
					|| d.getFecha().isBefore(r.getDesde()) || d.getFecha().isAfter(r.getHasta())) continue;
			porPersona.computeIfAbsent(d.getPersonal_id(), k -> new TreeMap<>()).put(d.getFecha(), d);
		}

		// Checadas de los días incluidos, tal como llegaron del equipo
		List<Checada> todas = marcasDAO.checadas(r.getDesde().atStartOfDay(), r.getHasta().plusDays(1).atStartOfDay());
		Set<String> diasIncluidos = new HashSet<>();
		porPersona.forEach((id, m) -> m.keySet().forEach(f -> diasIncluidos.add(id + "|" + f)));
		List<Checada> checadas = todas.stream().filter(c -> diasIncluidos.contains(c.getPersonal_id() + "|" + c.getFecha())).toList();
		boolean variosRelojes = checadas.stream().map(Checada::getReloj_id).distinct().count() > 1;
		Map<String, List<Checada>> checadasDia = new HashMap<>();
		for (Checada c : checadas) checadasDia.computeIfAbsent(c.getPersonal_id() + "|" + c.getFecha(), k -> new ArrayList<>()).add(c);

		List<FilaDescansoFestivo> filas = new ArrayList<>();
		for (Personal p : personas) {
			List<DiaDescanso> suyos = new ArrayList<>(porPersona.getOrDefault(p.getId(), Map.of()).values());
			String totales = totalesDescansos(suyos);
			if (suyos.isEmpty()) {
				filas.add(filaDescanso(p, totales).conceptos("Sin domingos, descansos ni festivos trabajados, ni festivos en el periodo.").build());
				continue;
			}
			for (DiaDescanso d : suyos) {
				List<Checada> delDia = checadasDia.getOrDefault(p.getId() + "|" + d.getFecha(), List.of());
				boolean sinDescanso = d.getDias_seguidos() != null && d.getDias_seguidos() >= 7;
				filas.add(filaDescanso(p, totales)
						.fecha(DIAS[d.getFecha().getDayOfWeek().getValue() - 1] + " " + d.getFecha().format(DMA))
						.programado(Validar.limpio(d.getProgramado()))
						.entrada(Validar.limpio(d.getEntrada()))
						.salida(Validar.limpio(d.getSalida()))
						.trabajado(horas(d.getTrabajado_min(), false))
						.checadas(delDia.stream().map(c -> checada(c, variosRelojes)).collect(Collectors.joining("  ")))
						.conceptos(Validar.limpio(d.getConceptos()))
						.incidencias(Validar.limpio(d.getIncidencias()))
						.sinDescanso(sinDescanso ? 1 : 0)
						.build());
			}
		}

		Map<String, Object> par = parametrosEmpresa(empresa);
		par.put("PERIODO", "Del " + r.getDesde().format(DMA) + " al " + r.getHasta().format(DMA));
		par.put("GENERADO", LocalDateTime.now().format(GENERADO));
		par.put("HUELLA", huella(checadas));
		par.put("NOTA", NOTA_DESCANSOS);
		par.put("LEYENDA", leyenda(checaComida(), variosRelojes));
		byte[] bytes = generador.generar("descansos_festivos", formato, par, filas, "Descansos y festivos");
		String nombre = "descansos-festivos_" + r.getDesde() + "_" + r.getHasta() + "." + formato.extension;
		return new Archivo(bytes, formato.tipo, nombre);
	}

	private static FilaDescansoFestivo.FilaDescansoFestivoBuilder filaDescanso(Personal p, String totales) {
		return FilaDescansoFestivo.builder().personaId(p.getId()).numero(p.getNumero()).nombre(p.getNombre())
				.puesto(Validar.limpio(p.getPuesto())).departamento(Validar.limpio(p.getDepartamento())).totales(totales);
	}

	private static String totalesDescansos(List<DiaDescanso> dias) {
		if (dias.isEmpty()) return null;
		int domingos = 0, descansos = 0, minDescanso = 0, festTrab = 0, minFestivo = 0, festDesc = 0, sinDescanso = 0;
		for (DiaDescanso d : dias) {
			int min = pos(d.getTrabajado_min());
			if (Boolean.TRUE.equals(d.getDomingo())) domingos++;
			if (Boolean.TRUE.equals(d.getDescanso_trabajado())) { descansos++; minDescanso += min; }
			if (Boolean.TRUE.equals(d.getFestivo_trabajado())) { festTrab++; minFestivo += min; }
			else if (Validar.limpio(d.getFestivo()) != null) festDesc++;
			if (d.getDias_seguidos() != null && d.getDias_seguidos() >= 7) sinDescanso++;
		}
		return "Domingos trabajados: " + domingos + "     Descansos trabajados: " + descansos + " (" + duracion(minDescanso) + ")"
				+ "     Festivos trabajados: " + festTrab + " (" + duracion(minFestivo) + ")     Festivos descansados: " + festDesc
				+ "     Días de más sin descanso: " + sinDescanso;
	}

	// ==================== FALTAS, PERMISOS E INCAPACIDADES ====================
	static final String NOTA_FALTAS = "Falta: día con horario sin checada de entrada ni permiso de día completo, o retardo que las Reglas cuentan "
			+ "como falta. Incapacidad del IMSS: suspende la relación de trabajo (art. 42 fr. II), no es falta; el subsidio lo paga el IMSS. "
			+ "Con goce / sin goce / como trabajado: según el concepto del permiso. Art. 47 fr. X: más de 3 faltas en 30 días sin permiso "
			+ "ni causa justificada es causa de rescisión; antes de actuar, revísenlo con su abogado y den el aviso por escrito que pide ese artículo.";

	@Override
	@Transactional(readOnly = true)
	public Archivo faltasPermisos(ReporteFaltasRequest r, Formato formato) {
		Validar.que(r != null && r.getDesde() != null && r.getHasta() != null, "Indica el periodo (desde y hasta).");
		Validar.que(!r.getHasta().isBefore(r.getDesde()), "La fecha final no puede ser anterior a la inicial.");
		Validar.que(!r.getHasta().isAfter(r.getDesde().plusDays(MAX_DIAS - 1)), "El periodo no puede pasar de " + MAX_DIAS + " días.");
		List<Personal> personas = personas(r.getPersonal_ids());
		Empresa empresa = empresaCon(false);
		Set<Integer> ids = personas.stream().map(Personal::getId).collect(Collectors.toSet());

		// persona → renglones del periodo, por fecha y con la falta antes que los permisos del mismo día
		Map<Integer, List<Incidencia>> porPersona = new HashMap<>();
		for (Incidencia d : r.getDias() == null ? List.<Incidencia>of() : r.getDias()) {
			if (d == null || d.getPersonal_id() == null || d.getFecha() == null || !ids.contains(d.getPersonal_id())
					|| d.getFecha().isBefore(r.getDesde()) || d.getFecha().isAfter(r.getHasta())) continue;
			Validar.que("FALTA".equals(d.getTipo()) || "PERMISO".equals(d.getTipo()), "Tipo de incidencia no válido: " + d.getTipo() + ".");
			porPersona.computeIfAbsent(d.getPersonal_id(), k -> new ArrayList<>()).add(d);
		}
		porPersona.values().forEach(l -> l.sort((a, b) -> a.getFecha().equals(b.getFecha())
				? Boolean.compare(!"FALTA".equals(a.getTipo()), !"FALTA".equals(b.getTipo())) : a.getFecha().compareTo(b.getFecha())));

		List<FilaFaltaPermiso> filas = new ArrayList<>();
		for (Personal p : personas) {
			List<Incidencia> suyas = porPersona.getOrDefault(p.getId(), List.of());
			String totales = totalesFaltas(suyas);
			if (suyas.isEmpty()) {
				filas.add(filaFalta(p, totales).detalle("Sin faltas ni permisos en el periodo.").build());
				continue;
			}
			for (Incidencia d : suyas) {
				boolean falta = "FALTA".equals(d.getTipo());
				boolean aviso47 = falta && d.getFaltas_30_dias() != null && d.getFaltas_30_dias() >= 4;
				String detalle = Validar.limpio(d.getDetalle());
				if (aviso47) detalle = d.getFaltas_30_dias() + " faltas en 30 días (art. 47 fr. X)" + (detalle == null ? "" : ". " + detalle);
				filas.add(filaFalta(p, totales)
						.fecha(DIAS[d.getFecha().getDayOfWeek().getValue() - 1] + " " + d.getFecha().format(DMA))
						.programado(Validar.limpio(d.getProgramado()))
						.tipo(falta ? "Falta" : Boolean.TRUE.equals(d.getIncapacidad()) ? "Incapacidad" : "Permiso")
						.forma(Validar.limpio(d.getForma()))
						.conceptos(Validar.limpio(d.getConceptos()))
						.conGoce(horas(d.getCon_goce_min(), false))
						.sinGoce(horas(d.getSin_goce_min(), false))
						.trabajo(horas(d.getTrabajo_min(), false))
						.detalle(detalle)
						.resalta(aviso47 ? 2 : falta ? 1 : 0)
						.build());
			}
		}

		Map<String, Object> par = parametrosEmpresa(empresa);
		par.put("PERIODO", "Del " + r.getDesde().format(DMA) + " al " + r.getHasta().format(DMA));
		par.put("GENERADO", LocalDateTime.now().format(GENERADO));
		par.put("NOTA", NOTA_FALTAS);
		// Las faltas salen de lo que NO se checó: la huella cubre todas las checadas del periodo de estas personas
		par.put("HUELLA", huella(marcasDAO.checadas(r.getDesde().atStartOfDay(), r.getHasta().plusDays(1).atStartOfDay()).stream()
				.filter(c -> ids.contains(c.getPersonal_id())).toList()));
		byte[] bytes = generador.generar("faltas_permisos", formato, par, filas, "Faltas y permisos");
		String nombre = "faltas-permisos_" + r.getDesde() + "_" + r.getHasta() + "." + formato.extension;
		return new Archivo(bytes, formato.tipo, nombre);
	}

	private static FilaFaltaPermiso.FilaFaltaPermisoBuilder filaFalta(Personal p, String totales) {
		return FilaFaltaPermiso.builder().personaId(p.getId()).numero(p.getNumero()).nombre(p.getNombre())
				.puesto(Validar.limpio(p.getPuesto())).departamento(Validar.limpio(p.getDepartamento())).totales(totales);
	}

	private static String totalesFaltas(List<Incidencia> dias) {
		if (dias.isEmpty()) return null;
		int faltas = 0, incapacidad = 0, permisos = 0, conGoce = 0, sinGoce = 0, trabajo = 0, avisos = 0;
		for (Incidencia d : dias) {
			if ("FALTA".equals(d.getTipo())) {
				faltas++;
				if (d.getFaltas_30_dias() != null && d.getFaltas_30_dias() >= 4) avisos++;
				continue;
			}
			if (Boolean.TRUE.equals(d.getIncapacidad())) incapacidad++;
			else permisos++;
			conGoce += pos(d.getCon_goce_min());
			sinGoce += pos(d.getSin_goce_min());
			trabajo += pos(d.getTrabajo_min());
		}
		return "Faltas: " + faltas + "     Días de incapacidad: " + incapacidad + "     Permisos: " + permisos
				+ "     Con goce: " + duracion(conGoce) + "     Sin goce: " + duracion(sinGoce) + "     Como trabajado: " + duracion(trabajo)
				+ "     Avisos art. 47: " + avisos;
	}

	// ==================== INCIDENCIAS PARA NÓMINA ====================
	static final String NOTA_NOMINA = "Horas en decimal (1.50 = 1 h 30 min). Retardos: los que no cuentan ya como falta. Domingos trabajados: "
			+ "prima dominical del 25% (art. 71). Descansos y festivos trabajados: salario doble además del de ese día (arts. 73 y 75). "
			+ "Festivos descansados: con goce de sueldo (art. 74). Incapacidad: el IMSS paga el subsidio; no suma a permisos con o sin goce. "
			+ "Extra al doble y al triple según arts. 67 y 68 y los criterios de Reglas; la de sin autorizar es informativa. "
			+ "Conserve este archivo con la nómina del periodo (art. 804 fr. II y IV).";

	@Override
	@Transactional(readOnly = true)
	public Archivo incidenciasNomina(ReporteNominaRequest r, Formato formato) {
		Validar.que(formato == Formato.XLSX, "Las incidencias para nómina solo salen en Excel (formato=xlsx).");
		Validar.que(r != null && r.getDesde() != null && r.getHasta() != null, "Indica el periodo (desde y hasta).");
		Validar.que(!r.getHasta().isBefore(r.getDesde()), "La fecha final no puede ser anterior a la inicial.");
		Validar.que(!r.getHasta().isAfter(r.getDesde().plusDays(MAX_DIAS - 1)), "El periodo no puede pasar de " + MAX_DIAS + " días.");
		List<Personal> personas = personas(r.getPersonal_ids());
		Empresa empresa = empresaCon(false);
		Map<Integer, PersonaNomina> datos = new HashMap<>();
		for (PersonaNomina d : r.getPersonas() == null ? List.<PersonaNomina>of() : r.getPersonas()) {
			if (d != null && d.getPersonal_id() != null) datos.put(d.getPersonal_id(), d);
		}

		List<FilaIncidenciaNomina> filas = new ArrayList<>();
		for (Personal p : personas) {
			PersonaNomina d = datos.get(p.getId());
			FilaIncidenciaNomina.FilaIncidenciaNominaBuilder f = FilaIncidenciaNomina.builder().numero(p.getNumero()).nombre(p.getNombre())
					.puesto(Validar.limpio(p.getPuesto())).departamento(Validar.limpio(p.getDepartamento()));
			if (d == null) {
				filas.add(f.observaciones("Sin datos del periodo.").build());
				continue;
			}
			filas.add(f.diasProgramados(pos(d.getDias_programados())).diasTrabajados(pos(d.getDias_trabajados()))
					.faltas(pos(d.getFaltas())).retardos(pos(d.getRetardos())).faltasPorRetardos(pos(d.getFaltas_por_retardos()))
					.horasTrabajadas(decimal(d.getTrabajado_min())).horasDebe(decimal(d.getDebe_min()))
					.extraDobles(decimal(d.getDobles_min())).extraTriples(decimal(d.getTriples_min()))
					.extraSinAutorizar(decimal(d.getExtra_sin_autorizar_min()))
					.domingos(pos(d.getDomingos())).descansosTrabajados(pos(d.getDescansos_trabajados())).horasDescanso(decimal(d.getDescanso_min()))
					.festivosTrabajados(pos(d.getFestivos_trabajados())).horasFestivo(decimal(d.getFestivo_min()))
					.festivosDescansados(pos(d.getFestivos_descansados())).diasIncapacidad(pos(d.getDias_incapacidad()))
					.permisoConGoce(decimal(d.getCon_goce_min())).permisoSinGoce(decimal(d.getSin_goce_min())).permisoTrabajo(decimal(d.getTrabajo_min()))
					.permisosConcepto(Validar.limpio(d.getPermisos_concepto())).observaciones(Validar.limpio(d.getObservaciones()))
					.build());
		}

		// El extra sale de semanas que pueden empezar hasta 6 días antes del periodo
		Set<Integer> ids = personas.stream().map(Personal::getId).collect(Collectors.toSet());
		List<Checada> checadas = marcasDAO.checadas(r.getDesde().minusDays(6).atStartOfDay(), r.getHasta().plusDays(1).atStartOfDay()).stream()
				.filter(c -> ids.contains(c.getPersonal_id())).toList();
		Map<String, Object> par = parametrosEmpresa(empresa);
		par.put("PERIODO", "Del " + r.getDesde().format(DMA) + " al " + r.getHasta().format(DMA));
		par.put("GENERADO", LocalDateTime.now().format(GENERADO));
		par.put("HUELLA", huella(checadas));
		String notas = Validar.limpio(r.getNotas());
		par.put("NOTA", (notas == null ? "" : (notas.length() > 2000 ? notas.substring(0, 2000) : notas) + " ") + NOTA_NOMINA);
		byte[] bytes = generador.generar("incidencias_nomina", formato, par, filas, "Incidencias");
		String nombre = "incidencias-nomina_" + r.getDesde() + "_" + r.getHasta() + "." + formato.extension;
		return new Archivo(bytes, formato.tipo, nombre);
	}

	/** Minutos → horas con dos decimales (90 → 1.50). */
	static BigDecimal decimal(Integer min) {
		return BigDecimal.valueOf(pos(min)).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
	}

	// ==================== VACACIONES ====================
	/** Prima vacacional mínima (art. 80); la empresa puede pagar más (regla primaVacacional). */
	static final int PRIMA_VACACIONAL_MINIMA = 25;

	@Override
	@Transactional(readOnly = true)
	public List<SaldoVacaciones> saldosVacaciones(List<Integer> personalIds, LocalDate fecha) {
		LocalDate dia = fecha == null ? LocalDate.now() : fecha;
		List<Personal> personas = personas(personalIds);
		Map<Integer, List<LocalDate>> dias = diasVacaciones(personas, dia);
		LocalDate desde = vacacionesDesde();
		List<SaldoVacaciones> lista = new ArrayList<>();
		for (Personal p : personas) {
			SaldoVacaciones.SaldoVacacionesBuilder b = SaldoVacaciones.builder().personal_id(p.getId()).numero(p.getNumero()).nombre(p.getNombre())
					.ingreso(p.getFecha_ingreso());
			if (p.getFecha_ingreso() == null) {
				lista.add(b.aviso("Sin fecha de ingreso: captúrala en Empleados.").build());
				continue;
			}
			Vacaciones.Saldo s = Vacaciones.calcular(p.getFecha_ingreso(), dia, desde, dias.getOrDefault(p.getId(), List.of()));
			lista.add(b.antiguedad(antiguedad(s)).anios_cumplidos(s.aniosCumplidos())
					.anios(s.anios().stream().map(a -> new SaldoVacaciones.AnioVacaciones(a.numero(), a.inicio(), a.aniversario(), a.dias(),
							a.disfrutados(), a.pendientes(), a.limite(), a.vencido(), a.fechas())).toList())
					.pendientes(s.pendientes()).vencidos(s.vencidos()).anticipadas(s.anticipadas().size()).programadas(s.programadas())
					.proximo_aniversario(s.proximoAniversario()).dias_proximo(s.diasProximo()).build());
		}
		return lista;
	}

	@Override
	@Transactional(readOnly = true)
	public Archivo constanciaVacaciones(List<Integer> personalIds, LocalDate fecha) {
		LocalDate dia = fecha == null ? LocalDate.now() : fecha;
		List<Personal> personas = personas(personalIds);
		String sinIngreso = personas.stream().filter(p -> p.getFecha_ingreso() == null).map(Personal::getNombre).collect(Collectors.joining(", "));
		Validar.que(sinIngreso.isEmpty(), "Falta la fecha de ingreso de: " + sinIngreso + ". Captúrala en Empleados.");
		Empresa empresa = empresaCon(true);
		Map<Integer, List<LocalDate>> dias = diasVacaciones(personas, dia);
		LocalDate desde = vacacionesDesde();
		int prima = primaVacacional();

		List<FilaVacaciones> filas = new ArrayList<>();
		for (Personal p : personas) {
			Vacaciones.Saldo s = Vacaciones.calcular(p.getFecha_ingreso(), dia, desde, dias.getOrDefault(p.getId(), List.of()));
			FilaVacaciones.FilaVacacionesBuilder base = FilaVacaciones.builder().personaId(p.getId()).numero(p.getNumero()).nombre(p.getNombre())
					.ingreso(p.getFecha_ingreso().format(DMA)).texto(textoConstancia(p, s, prima)).resumen(resumenVacaciones(s));
			if (s.anios().isEmpty()) {
				filas.add(base.estado(s.aniosCumplidos() == 0 ? "Todavía no cumple su primer año." : "Sin años con saldo en el periodo que se revisa.").build());
				continue;
			}
			for (Vacaciones.Anio a : s.anios()) {
				filas.add(base.build().toBuilder()
						.anio(a.numero() + "º")
						.periodo(a.inicio().format(DMA) + " al " + a.aniversario().minusDays(1).format(DMA))
						.dias(a.dias()).disfrutados(a.disfrutados()).pendientes(a.pendientes())
						.limite(a.limite().format(DMA))
						.estado(a.pendientes() == 0 ? "Disfrutadas" : a.vencido() ? "Plazo vencido (art. 81)" : "Por disfrutar")
						.fechas(a.fechas().isEmpty() ? null : "Disfrutó: " + fechasCortas(a.fechas()))
						.resalta(a.vencido() ? 1 : 0)
						.build());
			}
		}

		Map<String, Object> par = parametrosEmpresa(empresa);
		par.put("FECHA_TEXTO", dia.getDayOfMonth() + " de " + MESES[dia.getMonthValue() - 1] + " de " + dia.getYear());
		par.put("NOTA", "Días de vacaciones: días laborables con goce de sueldo (arts. 76 y 78); se calculan con los permisos de día completo "
				+ "con el concepto Vacaciones capturados en el checador" + (desde == null ? "" : " desde el " + desde.format(DMA))
				+ ", aplicados al año más antiguo con saldo. Se revisan los años de servicio cumplidos en los últimos "
				+ Vacaciones.MESES_REVISION + " meses (6 para disfrutarlas y 1 año de prescripción, art. 516). Si hay días con el plazo "
				+ "vencido, revísenlo con su abogado y otórguenlos o páguenlos según corresponda.");
		byte[] bytes = generador.generar("constancia_vacaciones", Formato.PDF, par, filas, null);
		String nombre = personas.size() == 1 ? "constancia-vacaciones_" + personas.get(0).getNumero() + "_" + dia + ".pdf"
				: "constancia-vacaciones_" + dia + ".pdf";
		return new Archivo(bytes, Formato.PDF.tipo, nombre);
	}

	private String textoConstancia(Personal p, Vacaciones.Saldo s, int prima) {
		StringBuilder t = new StringBuilder();
		t.append(p.getNombre()).append(", número de empleado ").append(p.getNumero());
		if (Validar.limpio(p.getPuesto()) != null) t.append(", puesto ").append(Validar.limpio(p.getPuesto()));
		t.append(", ingresó a trabajar el ").append(p.getFecha_ingreso().format(DMA)).append(" y a esta fecha tiene una antigüedad de ")
				.append(antiguedad(s)).append(". ");
		int n = s.aniosCumplidos();
		if (n == 0) {
			t.append("Todavía no cumple su primer año de servicio: al cumplirlo, el ").append(s.proximoAniversario().format(DMA))
					.append(", le corresponderán ").append(s.diasProximo()).append(" días de vacaciones");
		} else {
			LocalDate aniversario = p.getFecha_ingreso().plusYears(n);
			t.append("Por su ").append(n).append("º año de servicio, cumplido el ").append(aniversario.format(DMA))
					.append(", le corresponden ").append(Vacaciones.diasPorAnio(n)).append(" días de vacaciones");
		}
		LocalDate aniversario = n == 0 ? s.proximoAniversario() : p.getFecha_ingreso().plusYears(n);
		t.append(" pagadas (art. 76), con una prima vacacional de ").append(prima).append("% sobre los salarios de esos días (art. 80), que ")
				.append(n == 0 ? "deberá" : "debe").append(" disfrutar a más tardar el ").append(aniversario.plusMonths(6).minusDays(1).format(DMA))
				.append(" (art. 81).");
		if (n > 0) {
			t.append(" Al cumplir ").append(n + 1).append(" años, el ").append(s.proximoAniversario().format(DMA)).append(", le corresponderán ")
					.append(s.diasProximo()).append(" días.");
		}
		return t.toString();
	}

	private static String resumenVacaciones(Vacaciones.Saldo s) {
		StringBuilder t = new StringBuilder("Días pendientes: ").append(s.pendientes());
		if (s.vencidos() > 0) t.append(" (").append(s.vencidos()).append(" con el plazo del art. 81 vencido)");
		t.append(".");
		if (!s.anticipadas().isEmpty()) {
			t.append(" Tomadas a cuenta del año en curso: ").append(s.anticipadas().size()).append(" (").append(fechasCortas(s.anticipadas())).append(").");
		}
		if (!s.programadas().isEmpty()) t.append(" Programadas: ").append(fechasCortas(s.programadas())).append(".");
		return t.toString();
	}

	/** "2 años y 9 meses", "1 año", "5 meses". */
	private static String antiguedad(Vacaciones.Saldo s) {
		int a = s.antiguedad().getYears(), m = s.antiguedad().getMonths();
		String anios = a == 0 ? null : a + (a == 1 ? " año" : " años");
		String meses = m == 0 ? null : m + (m == 1 ? " mes" : " meses");
		if (anios == null && meses == null) return "menos de un mes";
		if (anios == null) return meses;
		return meses == null ? anios : anios + " y " + meses;
	}

	private static String fechasCortas(List<LocalDate> fechas) {
		DateTimeFormatter f = DateTimeFormatter.ofPattern("dd/MM/yy");
		return fechas.stream().map(d -> d.format(f)).collect(Collectors.joining(", "));
	}

	/**
	 * Fechas con permiso de día completo de Vacaciones (concepto con clave VAC o "vacaciones" en el nombre) de cada persona,
	 * de los últimos 18 meses hasta un año después de la fecha (las programadas).
	 */
	private Map<Integer, List<LocalDate>> diasVacaciones(List<Personal> personas, LocalDate dia) {
		Set<Integer> conceptos = configuracionDAO.conceptosPermiso().stream()
				.filter(c -> "VAC".equalsIgnoreCase(Validar.limpio(c.getClave())) || (c.getNombre() != null && c.getNombre().toLowerCase().contains("vacacion")))
				.map(ConceptoPermiso::getId).collect(Collectors.toSet());
		Set<Integer> ids = personas.stream().map(Personal::getId).collect(Collectors.toSet());
		Map<Integer, List<LocalDate>> m = new HashMap<>();
		for (Permiso p : permisosDAO.listar(dia.minusMonths(Vacaciones.MESES_REVISION), dia.plusYears(1))) {
			if (!ids.contains(p.getPersonal_id()) || !"DIA_COMPLETO".equals(p.getTipo()) || p.getPartes() == null) continue;
			if (p.getPartes().stream().anyMatch(x -> conceptos.contains(x.getConcepto_id()))) {
				m.computeIfAbsent(p.getPersonal_id(), k -> new ArrayList<>()).add(p.getFecha());
			}
		}
		return m;
	}

	/** Regla vacacionesDesde: desde cuándo se registran las vacaciones en el sistema (lo anterior se da por saldado). */
	private LocalDate vacacionesDesde() {
		Object v = configuracionService.reglas().get("vacacionesDesde");
		if (v == null || v.toString().isBlank()) return null;
		try {
			return LocalDate.parse(v.toString().trim());
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** Regla primaVacacional (%); nunca menos del 25% del art. 80. */
	private int primaVacacional() {
		Object v = configuracionService.reglas().get("primaVacacional");
		int prima = v instanceof Number n ? n.intValue() : PRIMA_VACACIONAL_MINIMA;
		return Math.max(PRIMA_VACACIONAL_MINIMA, prima);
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
		par.put("CHECA_COMIDA", checaComida());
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
