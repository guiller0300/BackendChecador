package com.checador.service;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.checador.DAO.AsignacionesDAO;
import com.checador.DAO.ConfiguracionDAO;
import com.checador.DAO.HorariosDAO;
import com.checador.DAO.PermisosDAO;
import com.checador.DAO.PersonalDAO;
import com.checador.DAO.RelojesDAO;
import com.checador.DAO.TurnosDAO;
import com.checador.POJO.Asignacion;
import com.checador.POJO.ConceptoPermiso;
import com.checador.POJO.Empresa;
import com.checador.POJO.Festivo;
import com.checador.POJO.Horario;
import com.checador.POJO.HorarioDia;
import com.checador.POJO.LimiteLey;
import com.checador.POJO.NuevaAsignacion;
import com.checador.POJO.ReglasRequest;
import com.checador.POJO.Reloj;
import com.checador.POJO.Turno;
import com.checador.util.NoEncontradoException;
import com.checador.util.Validar;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class LogicaConfiguracion implements ConfiguracionService {

	private static final Log bitacora = LogFactory.getLog(LogicaConfiguracion.class);

	private static final Set<String> PROTOCOLOS = Set.of("ADMS", "TCP");
	private static final Set<String> USOS = Set.of("ACCESO", "COMEDOR", "AMBOS");
	private static final Set<String> ORIGENES = Set.of("MANUAL", "ROL");
	private static final Set<String> TIPOS_PERMISO = Set.of("ENTRADA_TARDE", "SALIDA_ANTICIPADA", "SALIDA_REGRESO", "DIA_COMPLETO");

	@Autowired TurnosDAO turnosDAO;
	@Autowired HorariosDAO horariosDAO;
	@Autowired RelojesDAO relojesDAO;
	@Autowired PersonalDAO personalDAO;
	@Autowired AsignacionesDAO asignacionesDAO;
	@Autowired ConfiguracionDAO configuracionDAO;
	@Autowired PermisosDAO permisosDAO;
	@Autowired ObjectMapper objectMapper;

	// ==================== TURNOS ====================
	@Override
	@Transactional
	public List<Turno> guardarTurnos(List<Turno> turnos) {
		Validar.que(turnos != null && !turnos.isEmpty(), "Debe haber al menos un turno.");
		Set<String> claves = new HashSet<>();
		for (Turno t : turnos) {
			Validar.texto(t.getClave(), 3, "la clave del turno");
			Validar.que(claves.add(t.getClave()), "La clave de turno " + t.getClave() + " está repetida.");
			Validar.texto(t.getNombre(), 30, "el nombre del turno " + t.getClave());
			Validar.que(t.getEntrada() != null && t.getSalida() != null, "Falta la entrada o la salida del turno " + t.getClave() + ".");
			if (t.getColor() == null || !t.getColor().matches("#[0-9a-fA-F]{6}")) t.setColor("#5f7a80");
		}
		turnosDAO.reemplazar(turnos);
		return turnosDAO.listar();
	}

	// ==================== HORARIOS ====================
	@Override
	public List<Horario> horarios() {
		return horariosDAO.listar();
	}

	@Override
	@Transactional
	public Horario guardarHorario(Horario h) {
		Validar.texto(h.getClave(), 15, "la clave del horario");
		Validar.texto(h.getNombre(), 120, "el nombre del horario");
		if (h.getOrigen() == null) h.setOrigen("MANUAL");
		Validar.opcion(h.getOrigen(), ORIGENES, "El origen");
		if (h.getDias() != null) {
			for (Map.Entry<Integer, HorarioDia> e : h.getDias().entrySet()) {
				Validar.que(e.getKey() != null && e.getKey() >= 0 && e.getKey() <= 6, "Los días van de 0 (domingo) a 6 (sábado).");
				HorarioDia d = e.getValue();
				Validar.que(d == null || (d.getEntrada() != null && d.getSalida() != null), "Falta la entrada o la salida de un día laborable.");
			}
		}
		if (h.getId() == null) {
			h.setId(horariosDAO.crear(h));
		} else {
			horariosDAO.buscar(h.getId()).orElseThrow(() -> new NoEncontradoException("El horario " + h.getId() + " no existe."));
			horariosDAO.actualizar(h);
		}
		return horariosDAO.buscar(h.getId()).orElseThrow();
	}

	// ==================== CHECADORES ====================
	@Override
	public List<Reloj> relojes() {
		return relojesDAO.listar();
	}

	@Override
	@Transactional
	public Reloj guardarReloj(Reloj r) {
		Validar.texto(r.getNombre(), 60, "el nombre del checador");
		r.setSerie(Validar.limpio(r.getSerie()));
		r.setIp(Validar.limpio(r.getIp()));
		if (r.getPuerto() == null) r.setPuerto(4370);
		if (r.getProtocolo() == null) r.setProtocolo("ADMS");
		if (r.getUso() == null) r.setUso("ACCESO");
		Validar.opcion(r.getProtocolo(), PROTOCOLOS, "El protocolo");
		Validar.opcion(r.getUso(), USOS, "El uso");
		if (r.getId() == null) {
			r.setId(relojesDAO.crear(r));
		} else {
			relojesDAO.buscar(r.getId()).orElseThrow(() -> new NoEncontradoException("El checador " + r.getId() + " no existe."));
			relojesDAO.actualizar(r);
		}
		return relojesDAO.buscar(r.getId()).orElseThrow();
	}

	// ==================== ASIGNACIONES ====================
	@Override
	@Transactional
	public List<Asignacion> asignar(NuevaAsignacion n) {
		Validar.que(n.getPersonal_id() != null && n.getHorario_id() != null && n.getDesde() != null,
				"Faltan datos de la asignación (persona, horario y fecha desde).");
		personalDAO.buscar(n.getPersonal_id()).orElseThrow(() -> new NoEncontradoException("La persona " + n.getPersonal_id() + " no existe."));
		horariosDAO.buscar(n.getHorario_id()).orElseThrow(() -> new NoEncontradoException("El horario " + n.getHorario_id() + " no existe."));

		// Igual que el front: la vigencia que sigue abierta se cierra un día antes; las que empezaban
		// en o después de la nueva fecha quedan reemplazadas.
		for (Asignacion a : asignacionesDAO.listarPorPersona(n.getPersonal_id())) {
			if (a.getHasta() != null && a.getHasta().isBefore(n.getDesde())) continue;
			if (!a.getDesde().isBefore(n.getDesde())) {
				asignacionesDAO.eliminar(a.getId());
			} else {
				asignacionesDAO.cambiarHasta(a.getId(), n.getDesde().minusDays(1));
			}
		}
		asignacionesDAO.crear(new Asignacion(null, n.getPersonal_id(), n.getHorario_id(), n.getDesde(), null));
		return asignacionesDAO.listar();
	}

	// ==================== REGLAS ====================
	private static final Set<String> CRITERIOS_TOPE = Set.of("UNIFORME", "PROPORCIONAL");
	private static final Set<String> CRITERIOS_TRIPLE = Set.of("ESTRICTO", "HORAS_SEMANA");

	@Override
	public Map<String, Object> reglas() {
		Map<String, Object> m = new LinkedHashMap<>();
		configuracionDAO.reglas().forEach((k, v) -> {
			try {
				m.put(k, v == null ? null : objectMapper.readValue(v, Object.class));
			} catch (JsonProcessingException e) {
				m.put(k, v); // valor capturado a mano en la tabla, sin formato JSON
			}
		});
		return m;
	}

	@Override
	@Transactional
	public ReglasRequest guardarReglas(ReglasRequest r) {
		if (r.getReglas() != null) {
			Map<String, String> json = new LinkedHashMap<>();
			r.getReglas().forEach((k, v) -> {
				Validar.que(k != null && k.length() <= 40, "Nombre de regla inválido: " + k);
				// Tope semanal de nocturna y mixta (motor del front, CRITERIO_TOPE): solo esos dos valores.
				if ("criterioTopeSemanal".equals(k)) {
					Validar.que(v == null || CRITERIOS_TOPE.contains(v),
							"criterioTopeSemanal debe ser UNIFORME o PROPORCIONAL.");
				}
				// Qué se paga triple (motor del front, CRITERIO_TRIPLE).
				if ("criterioTriple".equals(k)) {
					Validar.que(v == null || CRITERIOS_TRIPLE.contains(v), "criterioTriple debe ser ESTRICTO o HORAS_SEMANA.");
				}
				try {
					String s = objectMapper.writeValueAsString(v);
					Validar.que(s.length() <= 200, "El valor de la regla " + k + " es demasiado largo.");
					json.put(k, s);
				} catch (JsonProcessingException e) {
					throw new IllegalArgumentException("Valor inválido en la regla " + k);
				}
			});
			configuracionDAO.reemplazarReglas(json);
		}
		if (r.getLimitesLey() != null) {
			Set<Integer> anios = new HashSet<>();
			for (LimiteLey l : r.getLimitesLey()) {
				Validar.que(l.getAnio() != null && l.getHoras() != null && l.getExtraDobleSemana() != null,
						"Cada año de la tabla de límites necesita año, horas y horas extra al doble.");
				Validar.que(anios.add(l.getAnio()), "El año " + l.getAnio() + " está repetido en los límites de ley.");
			}
			configuracionDAO.reemplazarLimitesLey(r.getLimitesLey());
		}
		return new ReglasRequest(reglas(), configuracionDAO.limitesLey());
	}

	// ==================== EMPRESA ====================
	@Override
	public Empresa empresa() {
		return configuracionDAO.empresa();
	}

	@Override
	@Transactional
	public Empresa guardarEmpresa(Empresa e) {
		Validar.que(e != null, "Faltan los datos de la empresa.");
		e.setRazon_social(largo(e.getRazon_social(), 150, "La razón social"));
		String rfc = Validar.limpio(e.getRfc());
		if (rfc != null) {
			rfc = rfc.toUpperCase();
			Validar.que(rfc.matches("[A-ZÑ&]{3,4}\\d{6}[A-Z0-9]{3}"), "El RFC no tiene el formato correcto (12 o 13 caracteres).");
		}
		e.setRfc(rfc);
		e.setRegistro_patronal(largo(e.getRegistro_patronal(), 20, "El registro patronal"));
		e.setDomicilio(largo(e.getDomicilio(), 250, "El domicilio"));
		e.setCiudad(largo(e.getCiudad(), 100, "La ciudad"));
		e.setRepresentante(largo(e.getRepresentante(), 120, "El representante"));
		e.setCargo_representante(largo(e.getCargo_representante(), 80, "El cargo del representante"));
		configuracionDAO.guardarEmpresa(e);
		return configuracionDAO.empresa();
	}

	/** Texto opcional: vacío → null; si trae algo, no puede pasar de max. */
	private static String largo(String valor, int max, String campo) {
		String v = Validar.limpio(valor);
		Validar.que(v == null || v.length() <= max, campo + " no puede pasar de " + max + " caracteres.");
		return v;
	}

	// ==================== CONCEPTOS DE PERMISO ====================
	@Override
	@Transactional
	public List<ConceptoPermiso> guardarConceptos(List<ConceptoPermiso> conceptos) {
		Validar.que(conceptos != null, "Falta la lista de conceptos.");
		Map<Integer, ConceptoPermiso> actuales = new LinkedHashMap<>();
		configuracionDAO.conceptosPermiso().forEach(c -> actuales.put(c.getId(), c));

		int siguiente = actuales.keySet().stream().mapToInt(Integer::intValue).max().orElse(0);
		for (ConceptoPermiso c : conceptos) {
			if (c.getId() != null) siguiente = Math.max(siguiente, c.getId());
		}
		Set<Integer> enLista = new HashSet<>();
		for (ConceptoPermiso c : conceptos) {
			Validar.texto(c.getNombre(), 80, "el nombre del concepto");
			if (c.getClave() != null) Validar.que(c.getClave().length() <= 10, "La clave " + c.getClave() + " pasa de 10 caracteres.");
			if (c.getTipoSugerido() != null) Validar.opcion(c.getTipoSugerido(), TIPOS_PERMISO, "El tipo sugerido");
			if (c.getId() == null) c.setId(++siguiente);
			Validar.que(enLista.add(c.getId()), "El concepto " + c.getId() + " está repetido.");
		}
		for (ConceptoPermiso c : conceptos) {
			if (actuales.containsKey(c.getId())) configuracionDAO.actualizarConcepto(c);
			else configuracionDAO.insertarConcepto(c);
		}
		// Los que ya no vienen se borran; si algún permiso los usa solo se desactivan (para no perder la nómina pasada).
		for (ConceptoPermiso viejo : actuales.values()) {
			if (enLista.contains(viejo.getId())) continue;
			if (permisosDAO.conceptoEnUso(viejo.getId())) {
				viejo.setActivo(false);
				configuracionDAO.actualizarConcepto(viejo);
				bitacora.info("Concepto " + viejo.getId() + " en uso: se desactiva en lugar de borrarse.");
			} else {
				configuracionDAO.eliminarConcepto(viejo.getId());
			}
		}
		return configuracionDAO.conceptosPermiso();
	}

	// ==================== FESTIVOS ====================
	@Override
	public List<Festivo> festivos() {
		return configuracionDAO.festivos();
	}

	@Override
	@Transactional
	public List<Festivo> guardarFestivos(List<Festivo> festivos) {
		Validar.que(festivos != null, "Falta la lista de festivos.");
		Set<Object> fechas = new HashSet<>();
		for (Festivo f : festivos) {
			Validar.que(f.getFecha() != null, "Falta la fecha de un festivo.");
			Validar.texto(f.getNombre(), 80, "el nombre del festivo");
			Validar.que(fechas.add(f.getFecha()), "La fecha " + f.getFecha() + " está repetida.");
		}
		configuracionDAO.reemplazarFestivos(festivos);
		return configuracionDAO.festivos();
	}
}
