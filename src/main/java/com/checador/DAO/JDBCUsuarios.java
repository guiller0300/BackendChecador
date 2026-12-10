package com.checador.DAO;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.checador.POJO.UsuarioChecador;

@Repository
public class JDBCUsuarios extends BaseJDBC implements UsuariosDAO {

	private UsuarioChecador mapear(ResultSet rs, int i) throws SQLException {
		return new UsuarioChecador(rs.getInt("personal_id"), rs.getString("rol"), booleano(rs, "cambiar"), entero(rs, "intentos"),
				fechaHora(rs, "bloqueado_hasta"), fechaHora(rs, "ultimo_acceso"));
	}

	@Override
	public List<UsuarioChecador> listar() {
		return jdbcTemplate.query("SELECT * FROM checador_usuarios WHERE activo = TRUE ORDER BY personal_id", this::mapear);
	}

	@Override
	public Optional<UsuarioChecador> buscar(int personalId) {
		return jdbcTemplate.query("SELECT * FROM checador_usuarios WHERE personal_id = ? AND activo = TRUE", this::mapear, personalId)
				.stream().findFirst();
	}

	@Override
	public Optional<String> contrasenaHash(int personalId) {
		return jdbcTemplate.queryForList("SELECT contrasena_hash FROM checador_usuarios WHERE personal_id = ? AND activo = TRUE", String.class,
				personalId).stream().findFirst();
	}

	@Override
	public void guardar(int personalId, String rol, String contrasenaHash, boolean cambiar) {
		// Llave = persona: si el acceso estaba quitado (activo = 0) se reactiva la misma fila.
		int n = contrasenaHash == null
				? jdbcTemplate.update("UPDATE checador_usuarios SET rol = ?, activo = TRUE, " + MODIFICADO + " WHERE personal_id = ?",
						rol, usuario(), personalId)
				: jdbcTemplate.update("UPDATE checador_usuarios SET rol = ?, contrasena_hash = ?, cambiar = ?, intentos = 0, bloqueado_hasta = NULL, "
						+ "activo = TRUE, " + MODIFICADO + " WHERE personal_id = ?", rol, contrasenaHash, cambiar, usuario(), personalId);
		if (n == 0) {
			jdbcTemplate.update("INSERT INTO checador_usuarios (personal_id, rol, contrasena_hash, cambiar, creado_por) VALUES (?, ?, ?, ?, ?)",
					personalId, rol, contrasenaHash, cambiar, usuario());
		}
	}

	@Override
	public void cambiarContrasena(int personalId, String contrasenaHash, boolean cambiar) {
		jdbcTemplate.update("UPDATE checador_usuarios SET contrasena_hash = ?, cambiar = ?, intentos = 0, bloqueado_hasta = NULL, " + MODIFICADO
				+ " WHERE personal_id = ? AND activo = TRUE", contrasenaHash, cambiar, usuario(), personalId);
	}

	@Override
	public void quitar(int personalId) {
		desactivar("checador_usuarios", "personal_id = ?", personalId);
	}

	@Override
	public void registrarIntento(int personalId, int intentos, LocalDateTime bloqueadoHasta) {
		jdbcTemplate.update("UPDATE checador_usuarios SET intentos = ?, bloqueado_hasta = ? WHERE personal_id = ?", intentos, bloqueadoHasta,
				personalId);
	}

	@Override
	public void registrarAcceso(int personalId) {
		jdbcTemplate.update("UPDATE checador_usuarios SET intentos = 0, bloqueado_hasta = NULL, ultimo_acceso = ? WHERE personal_id = ?",
				LocalDateTime.now(), personalId);
	}

	@Override
	public int administradores() {
		Integer n = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM checador_usuarios u JOIN checador_personal p ON p.id = u.personal_id "
				+ "WHERE u.activo = TRUE AND p.activo = TRUE AND u.rol = 'ADMINISTRADOR'", Integer.class);
		return n == null ? 0 : n;
	}
}
