package com.checador.DAO;

import java.util.List;
import java.util.Optional;

import com.checador.POJO.Horario;

public interface HorariosDAO {
	/** Todos los horarios con sus 7 días (null = descanso). */
	List<Horario> listar();
	Optional<Horario> buscar(int id);
	Optional<Horario> buscarPorClave(String clave);
	int crear(Horario h);
	void actualizar(Horario h);
}
