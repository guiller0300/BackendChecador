package com.checador.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.checador.DAO.PermisosDAO;
import com.checador.DAO.PersonalDAO;
import com.checador.POJO.Permiso;
import com.checador.util.NoEncontradoException;
import com.checador.util.Validar;

/**
 * Permisos por día. El reparto entre conceptos (topes y excedentes) lo calcula el front con el motor
 * (src/motor/permisos.js) y llega en "partes"; aquí se valida y se guarda.
 */
@Service
public class LogicaPermisos implements PermisosService {

	private static final Set<String> TIPOS = Set.of("ENTRADA_TARDE", "SALIDA_ANTICIPADA", "SALIDA_REGRESO", "DIA_COMPLETO");

	@Autowired PermisosDAO permisosDAO;
	@Autowired PersonalDAO personalDAO;

	@Override
	public List<Permiso> listar(LocalDate desde, LocalDate hasta) {
		Validar.que(desde != null && hasta != null && !hasta.isBefore(desde), "Rango de fechas inválido.");
		return permisosDAO.listar(desde, hasta);
	}

	@Override
	@Transactional
	public Permiso guardar(Permiso p) {
		Validar.que(p.getPersonal_id() != null, "Falta la persona del permiso.");
		Validar.que(p.getFecha() != null, "Falta la fecha del permiso.");
		Validar.opcion(p.getTipo(), TIPOS, "El tipo de permiso");
		switch (p.getTipo()) {
			case "DIA_COMPLETO" -> { p.setHora(null); p.setHasta(null); }
			case "SALIDA_REGRESO" -> Validar.que(p.getHora() != null && p.getHasta() != null, "Falta la hora de salida o de regreso.");
			default -> { Validar.que(p.getHora() != null, "Falta la hora del permiso."); p.setHasta(null); }
		}
		Validar.que(p.getMinutos() == null || p.getMinutos() >= 0, "Los minutos del permiso no pueden ser negativos.");
		if (p.getMotivo() != null) Validar.que(p.getMotivo().length() <= 200, "El motivo no puede pasar de 200 caracteres.");
		personalDAO.buscar(p.getPersonal_id()).orElseThrow(() -> new NoEncontradoException("La persona " + p.getPersonal_id() + " no existe."));

		if (p.getId() == null) {
			p.setId(permisosDAO.crear(p));
		} else {
			permisosDAO.buscar(p.getId()).orElseThrow(() -> new NoEncontradoException("El permiso " + p.getId() + " no existe."));
			permisosDAO.actualizar(p);
		}
		return permisosDAO.buscar(p.getId()).orElseThrow();
	}

	@Override
	@Transactional
	public void eliminar(int id) {
		permisosDAO.buscar(id).orElseThrow(() -> new NoEncontradoException("El permiso " + id + " no existe."));
		permisosDAO.eliminar(id);
	}
}
