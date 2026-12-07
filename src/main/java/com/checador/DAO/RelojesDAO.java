package com.checador.DAO;

import java.util.List;
import java.util.Optional;

import com.checador.POJO.Reloj;

public interface RelojesDAO {
	List<Reloj> listar();
	Optional<Reloj> buscar(int id);
	Optional<Reloj> buscarPorSerie(String serie);
	int crear(Reloj reloj);
	void actualizar(Reloj reloj);
	/** Guarda el último contacto ADMS y, si el reloj no tiene IP, la que trae la petición. */
	void registrarConexion(int id, String ip);
}
