package com.checador.DAO;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.checador.POJO.AutorizacionExtra;

public interface ExtrasDAO {
	List<AutorizacionExtra> listar(LocalDate desde, LocalDate hasta);
	Optional<AutorizacionExtra> buscar(int id);
	Optional<AutorizacionExtra> buscarPorPersonaFecha(int personalId, LocalDate fecha);
	int crear(AutorizacionExtra a);
	void actualizar(AutorizacionExtra a);
	/** Guarda solo la aceptación del trabajador (aceptacion, fecha, medio, nota y firma). */
	void guardarAceptacion(AutorizacionExtra a);
	void eliminar(int id);
}
