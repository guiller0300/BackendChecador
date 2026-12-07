package com.checador.DAO;

import java.util.List;
import java.util.Optional;

import com.checador.POJO.CambioTurno;

public interface CambiosTurnoDAO {
	/** Todos, cancelados incluidos (la bitácora completa), por fecha. */
	List<CambioTurno> listar();
	Optional<CambioTurno> buscar(int id);
	int crear(CambioTurno c);
	void cancelar(int id, String motivo);
}
