package com.checador.service;

import java.util.Map;

public interface CatalogosService {
	/** { relojes, turnos, horarios, personal, asignaciones, festivos, reglas, limites_ley, conceptos_permiso } */
	Map<String, Object> catalogos();
}
