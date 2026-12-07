package com.checador.DAO;

import java.util.List;

import com.checador.POJO.Turno;

public interface TurnosDAO {
	List<Turno> listar();
	/** Reemplaza la lista completa; el orden de la lista es el de la rotación. */
	void reemplazar(List<Turno> turnos);
}
