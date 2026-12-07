package com.checador.DAO;

import java.time.LocalDate;
import java.util.List;

import com.checador.POJO.Asignacion;

public interface AsignacionesDAO {
	List<Asignacion> listar();
	List<Asignacion> listarPorPersona(int personalId);
	int crear(Asignacion a);
	void cambiarHasta(int id, LocalDate hasta);
	void eliminar(int id);
}
