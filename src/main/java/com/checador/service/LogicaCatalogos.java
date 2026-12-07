package com.checador.service;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.checador.DAO.AsignacionesDAO;
import com.checador.DAO.CambiosTurnoDAO;
import com.checador.DAO.ConfiguracionDAO;
import com.checador.DAO.HorariosDAO;
import com.checador.DAO.PersonalDAO;
import com.checador.DAO.RelojesDAO;
import com.checador.DAO.TurnosDAO;

@Service
public class LogicaCatalogos implements CatalogosService {

	@Autowired RelojesDAO relojesDAO;
	@Autowired TurnosDAO turnosDAO;
	@Autowired HorariosDAO horariosDAO;
	@Autowired PersonalDAO personalDAO;
	@Autowired AsignacionesDAO asignacionesDAO;
	@Autowired ConfiguracionDAO configuracionDAO;
	@Autowired ConfiguracionService configuracionService;
	@Autowired CambiosTurnoDAO cambiosTurnoDAO;

	@Override
	@Transactional(readOnly = true)
	public Map<String, Object> catalogos() {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("relojes", relojesDAO.listar());
		m.put("turnos", turnosDAO.listar());
		m.put("horarios", horariosDAO.listar());
		m.put("personal", personalDAO.listar());
		m.put("asignaciones", asignacionesDAO.listar());
		m.put("festivos", configuracionDAO.festivos());
		m.put("reglas", configuracionService.reglas());
		m.put("limites_ley", configuracionDAO.limitesLey());
		m.put("conceptos_permiso", configuracionDAO.conceptosPermiso());
		m.put("cambios_turno", cambiosTurnoDAO.listar());
		m.put("empresa", configuracionDAO.empresa());
		return m;
	}
}
