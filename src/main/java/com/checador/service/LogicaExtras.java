package com.checador.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.checador.DAO.ExtrasDAO;
import com.checador.DAO.PersonalDAO;
import com.checador.POJO.AutorizacionExtra;
import com.checador.util.NoEncontradoException;
import com.checador.util.Validar;

@Service
public class LogicaExtras implements ExtrasService {

	@Autowired ExtrasDAO extrasDAO;
	@Autowired PersonalDAO personalDAO;

	private static final Set<String> ACEPTACIONES = Set.of("ACEPTO", "RECHAZO");
	private static final Set<String> MEDIOS = Set.of("FIRMA", "DIGITAL", "OTRO");

	@Override
	public List<AutorizacionExtra> listar(LocalDate desde, LocalDate hasta) {
		Validar.que(desde != null && hasta != null && !hasta.isBefore(desde), "Rango de fechas inválido.");
		return extrasDAO.listar(desde, hasta);
	}

	@Override
	@Transactional
	public AutorizacionExtra guardar(AutorizacionExtra a) {
		Validar.que(a.getPersonal_id() != null && a.getFecha() != null, "Falta la persona o la fecha.");
		Validar.que(a.getMinutos() != null && a.getMinutos() >= 0 && a.getMinutos() <= 1440, "Los minutos autorizados deben estar entre 0 y 1440.");
		if (a.getMotivo() != null) Validar.que(a.getMotivo().length() <= 200, "El motivo no puede pasar de 200 caracteres.");
		if (a.getAutorizo() != null) Validar.que(a.getAutorizo().length() <= 80, "Quién autorizó no puede pasar de 80 caracteres.");
		personalDAO.buscar(a.getPersonal_id()).orElseThrow(() -> new NoEncontradoException("La persona " + a.getPersonal_id() + " no existe."));

		// Una autorización por persona y día: si ya existe (aunque llegue sin id), se actualiza esa.
		Optional<AutorizacionExtra> mismoDia = extrasDAO.buscarPorPersonaFecha(a.getPersonal_id(), a.getFecha());
		if (a.getId() == null) {
			if (mismoDia.isPresent()) a.setId(mismoDia.get().getId());
		} else {
			extrasDAO.buscar(a.getId()).orElseThrow(() -> new NoEncontradoException("La autorización " + a.getId() + " no existe."));
			Validar.que(mismoDia.isEmpty() || mismoDia.get().getId().equals(a.getId()),
					"Esa persona ya tiene tiempo extra autorizado ese día.");
		}
		// La aceptación se registra aparte (PUT /extras/{id}/aceptacion). Si se autorizan más minutos de los que
		// la persona aceptó, su aceptación vuelve a quedar pendiente.
		if (a.getId() == null) {
			a.setId(extrasDAO.crear(a));
		} else {
			AutorizacionExtra antes = extrasDAO.buscar(a.getId()).orElseThrow();
			extrasDAO.actualizar(a);
			if (antes.getAceptacion() != null && a.getMinutos() > antes.getMinutos()) {
				AutorizacionExtra pendiente = new AutorizacionExtra();
				pendiente.setId(a.getId());
				extrasDAO.guardarAceptacion(pendiente);
			}
		}
		return extrasDAO.buscar(a.getId()).orElseThrow();
	}

	@Override
	@Transactional
	public AutorizacionExtra aceptacion(int id, AutorizacionExtra datos) {
		AutorizacionExtra a = extrasDAO.buscar(id).orElseThrow(() -> new NoEncontradoException("La autorización " + id + " no existe."));
		// Lo que la persona firmó en pantalla no se cambia a mano. Si le autorizan más minutos, vuelve a quedar pendiente
		// (guardar) y la vuelve a firmar.
		Validar.que(a.getAceptacion_firma_id() == null,
				"La persona firmó en pantalla esta autorización: no se cambia a mano. Si cambian los minutos, la vuelve a firmar.");
		String acepta = datos == null ? null : datos.getAceptacion();
		if (acepta == null) {
			// Volver a pendiente
			a.setAceptacion(null);
			a.setAceptacion_fecha(null);
			a.setAceptacion_medio(null);
			a.setAceptacion_nota(null);
		} else {
			Validar.opcion(acepta, ACEPTACIONES, "La aceptación");
			Validar.opcion(datos.getAceptacion_medio(), MEDIOS, "El medio de aceptación");
			if (datos.getAceptacion_nota() != null) Validar.que(datos.getAceptacion_nota().length() <= 200, "La nota no puede pasar de 200 caracteres.");
			// Lo ya trabajado se paga aunque no se haya aceptado: solo se puede rechazar lo que todavía no se trabaja.
			Validar.que(!"RECHAZO".equals(acepta) || !a.getFecha().isBefore(LocalDate.now()),
					"Ese tiempo extra ya se trabajó: no se puede marcar como no aceptado.");
			a.setAceptacion(acepta);
			a.setAceptacion_fecha(datos.getAceptacion_fecha() != null ? datos.getAceptacion_fecha() : LocalDateTime.now());
			a.setAceptacion_medio(datos.getAceptacion_medio());
			a.setAceptacion_nota(datos.getAceptacion_nota());
		}
		extrasDAO.guardarAceptacion(a);
		return extrasDAO.buscar(id).orElseThrow();
	}

	@Override
	@Transactional
	public void eliminar(int id) {
		extrasDAO.buscar(id).orElseThrow(() -> new NoEncontradoException("La autorización " + id + " no existe."));
		extrasDAO.eliminar(id);
	}
}
