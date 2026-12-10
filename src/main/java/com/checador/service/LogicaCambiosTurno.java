package com.checador.service;

import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.checador.DAO.CambiosTurnoDAO;
import com.checador.DAO.PersonalDAO;
import com.checador.POJO.CambioTurno;
import com.checador.POJO.Personal;
import com.checador.util.NoEncontradoException;
import com.checador.util.Validar;

/**
 * Bitácora de cambios de turno. Aquí se cuida la integridad (quién, qué día, que no se cubra dos veces, que una
 * devolución pague el intercambio correcto). Las reglas de ley que dependen del rol de cada quien (doble turno,
 * descanso entre turnos, descanso semanal, horas extra) las evalúa el front con src/motor/cambios.js antes de enviar.
 */
@Service
public class LogicaCambiosTurno implements CambiosTurnoService {

	private static final Set<String> TIPOS = Set.of("INTERCAMBIO", "COBERTURA", "DEVOLUCION", "MOVER_DESCANSO");

	@Autowired CambiosTurnoDAO cambiosDAO;
	@Autowired PersonalDAO personalDAO;

	@Override
	public List<CambioTurno> listar() {
		return cambiosDAO.listar();
	}

	private Personal persona(Integer id, String quien) {
		Personal p = personalDAO.buscar(id).orElseThrow(() -> new NoEncontradoException("La persona " + id + " no existe."));
		Validar.que(p.getActivo() == null || p.getActivo(), quien + " (" + p.getNombre() + ") está dada de baja.");
		return p;
	}

	@Override
	@Transactional
	public CambioTurno registrar(CambioTurno c) {
		Validar.opcion(c.getTipo(), TIPOS, "El tipo de cambio");
		Validar.que(c.getFecha() != null, "Falta la fecha del cambio.");
		Validar.que(c.getPersonal_id() != null, "Falta la persona del turno.");
		Validar.que(c.getEntrada() != null && c.getSalida() != null, "Falta el horario del turno (entrada y salida).");
		if (c.getComida_min() == null) c.setComida_min(0);
		Validar.que(c.getComida_min() >= 0 && c.getComida_min() <= 180, "Los minutos de comida deben estar entre 0 y 180.");
		c.setMotivo(Validar.limpio(c.getMotivo()));
		c.setSolicito(Validar.limpio(c.getSolicito()));
		c.setAutorizo(Validar.limpio(c.getAutorizo()));
		if (c.getMotivo() != null) Validar.que(c.getMotivo().length() <= 200, "El motivo no puede pasar de 200 caracteres.");
		if (c.getSolicito() != null) Validar.que(c.getSolicito().length() <= 80, "Quién lo pidió no puede pasar de 80 caracteres.");
		Validar.texto(c.getAutorizo(), 80, "quién autorizó el cambio");
		persona(c.getPersonal_id(), "La persona del turno");

		List<CambioTurno> vigentes = cambiosDAO.listar().stream().filter(x -> !Boolean.TRUE.equals(x.getCancelado())).toList();

		if ("MOVER_DESCANSO".equals(c.getTipo())) {
			c.setCubre_id(null);
			Validar.que(c.getFecha_descanso() != null, "Falta el día que descansa a cambio.");
			long dias = Math.abs(ChronoUnit.DAYS.between(c.getFecha(), c.getFecha_descanso()));
			Validar.que(dias >= 1 && dias <= 6, "El descanso se mueve dentro de la misma semana (1 a 6 días de diferencia).");
			Validar.que(vigentes.stream().noneMatch(x -> "MOVER_DESCANSO".equals(x.getTipo()) && x.getPersonal_id().equals(c.getPersonal_id())
					&& (c.getFecha().equals(x.getFecha()) || c.getFecha().equals(x.getFecha_descanso())
							|| c.getFecha_descanso().equals(x.getFecha()) || c.getFecha_descanso().equals(x.getFecha_descanso()))),
					"Esa persona ya tiene un descanso movido en esos días; cancélalo primero.");
		} else {
			c.setFecha_descanso(null);
			Validar.que(c.getCubre_id() != null, "Falta quién cubre el turno.");
			Validar.que(!c.getCubre_id().equals(c.getPersonal_id()), "Una persona no puede cubrirse a sí misma.");
			persona(c.getCubre_id(), "Quien cubre");
			Validar.que(vigentes.stream().noneMatch(x -> x.getCubre_id() != null && x.getFecha().equals(c.getFecha())
					&& x.getPersonal_id().equals(c.getPersonal_id())),
					"Ese turno ya tiene un cambio registrado ese día; cancélalo primero.");
			Validar.que(vigentes.stream().noneMatch(x -> x.getFecha().equals(c.getFecha()) && Objects.equals(x.getCubre_id(), c.getCubre_id())),
					"Quien cubre ya cubre otro turno ese día (sería doble turno, art. 68: máximo 12 h por día).");
		}

		if ("COBERTURA".equals(c.getTipo())) {
			if (c.getGoce() == null) c.setGoce(false);
		} else {
			c.setGoce(null);
		}

		if ("DEVOLUCION".equals(c.getTipo())) {
			Validar.que(c.getDevuelve_id() != null, "Falta el intercambio que se devuelve.");
			CambioTurno orig = cambiosDAO.buscar(c.getDevuelve_id())
					.orElseThrow(() -> new NoEncontradoException("El cambio " + c.getDevuelve_id() + " no existe."));
			Validar.que("INTERCAMBIO".equals(orig.getTipo()) && !Boolean.TRUE.equals(orig.getCancelado()),
					"Solo se devuelve un intercambio vigente.");
			Validar.que(orig.getCubre_id().equals(c.getPersonal_id()) && orig.getPersonal_id().equals(c.getCubre_id()),
					"La devolución va al revés del intercambio: quien debía el día cubre a quien lo cubrió.");
			Validar.que(vigentes.stream().noneMatch(x -> "DEVOLUCION".equals(x.getTipo()) && c.getDevuelve_id().equals(x.getDevuelve_id())),
					"Ese intercambio ya está devuelto.");
		} else {
			c.setDevuelve_id(null);
		}

		c.setId(cambiosDAO.crear(c));
		return cambiosDAO.buscar(c.getId()).orElseThrow();
	}

	@Override
	@Transactional
	public CambioTurno cancelar(int id, String motivo) {
		CambioTurno c = cambiosDAO.buscar(id).orElseThrow(() -> new NoEncontradoException("El cambio " + id + " no existe."));
		Validar.que(!Boolean.TRUE.equals(c.getCancelado()), "Ese cambio ya está cancelado.");
		String m = Validar.limpio(motivo);
		Validar.texto(m, 200, "el motivo de la cancelación");
		// Si el intercambio ya no va, su devolución tampoco: se cancelan juntos. La devolución sola sí se puede
		// cancelar y el intercambio queda pendiente de devolver.
		if ("INTERCAMBIO".equals(c.getTipo())) {
			String mDev = "Se canceló el intercambio que pagaba: " + m;
			String motivoDev = mDev.length() > 200 ? mDev.substring(0, 200) : mDev;
			cambiosDAO.listar().stream()
					.filter(x -> "DEVOLUCION".equals(x.getTipo()) && Integer.valueOf(id).equals(x.getDevuelve_id())
							&& !Boolean.TRUE.equals(x.getCancelado()))
					.forEach(x -> cambiosDAO.cancelar(x.getId(), motivoDev));
		}
		cambiosDAO.cancelar(id, m);
		return cambiosDAO.buscar(id).orElseThrow();
	}
}
