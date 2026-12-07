package com.checador.service;

import java.util.List;

import com.checador.POJO.CambioTurno;

public interface CambiosTurnoService {
	List<CambioTurno> listar();
	CambioTurno registrar(CambioTurno c);
	CambioTurno cancelar(int id, String motivo);
}
