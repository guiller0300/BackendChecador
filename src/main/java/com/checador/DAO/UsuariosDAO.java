package com.checador.DAO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.checador.POJO.UsuarioChecador;

public interface UsuariosDAO {
	/** Solo los vigentes (activo = 1). */
	List<UsuarioChecador> listar();
	Optional<UsuarioChecador> buscar(int personalId);
	Optional<String> contrasenaHash(int personalId);
	/** Alta o cambio; reactiva la fila si el acceso estaba quitado. contrasenaHash null = conserva la que tiene. */
	void guardar(int personalId, String rol, String contrasenaHash, boolean cambiar);
	void cambiarContrasena(int personalId, String contrasenaHash, boolean cambiar);
	void quitar(int personalId);
	void registrarIntento(int personalId, int intentos, LocalDateTime bloqueadoHasta);
	void registrarAcceso(int personalId);
	/** Administradores vigentes cuya persona sigue activa. */
	int administradores();
}
