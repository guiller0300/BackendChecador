package com.checador.DAO;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.checador.POJO.Permiso;

public interface PermisosDAO {
	/** Permisos con sus partes entre dos fechas (inclusivas). */
	List<Permiso> listar(LocalDate desde, LocalDate hasta);
	Optional<Permiso> buscar(int id);
	int crear(Permiso p);
	void actualizar(Permiso p);
	void eliminar(int id);
	boolean conceptoEnUso(int conceptoId);
}
