package com.checador.DAO;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.checador.POJO.Personal;

public interface PersonalDAO {
	List<Personal> listar();
	Optional<Personal> buscar(int id);
	/** numero (PIN del checador) → id de la persona. */
	Map<String, Integer> idsPorNumero();
	int crear(Personal p);
	void actualizar(Personal p);
}
