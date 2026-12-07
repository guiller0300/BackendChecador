package com.checador.service;

import java.time.LocalDate;
import java.util.List;

import com.checador.POJO.AutorizacionExtra;

public interface ExtrasService {
	List<AutorizacionExtra> listar(LocalDate desde, LocalDate hasta);
	/** Si ya hay una autorización para esa persona y fecha, se actualiza (una por día). */
	AutorizacionExtra guardar(AutorizacionExtra a);
	void eliminar(int id);
	/** Registra si el trabajador aceptó o no el tiempo extra autorizado. */
	AutorizacionExtra aceptacion(int id, AutorizacionExtra datos);
}
