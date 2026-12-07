package com.checador.service;

import java.time.LocalDate;
import java.util.List;

import com.checador.POJO.Permiso;

public interface PermisosService {
	List<Permiso> listar(LocalDate desde, LocalDate hasta);
	Permiso guardar(Permiso p);
	void eliminar(int id);
}
