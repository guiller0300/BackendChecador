package com.checador.DAO;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.checador.POJO.CambioTurno;

@Repository
public class JDBCCambiosTurno extends BaseJDBC implements CambiosTurnoDAO {

	private CambioTurno mapear(ResultSet rs, int i) throws SQLException {
		return new CambioTurno(rs.getInt("id"), fecha(rs, "fecha"), rs.getString("tipo"), rs.getInt("personal_id"), entero(rs, "cubre_id"),
				hora(rs, "entrada"), hora(rs, "salida"), entero(rs, "comida_min"), fecha(rs, "fecha_descanso"), entero(rs, "devuelve_id"),
				booleano(rs, "goce"), rs.getString("motivo"), rs.getString("solicito"), rs.getString("autorizo"), rs.getBoolean("cancelado"),
				rs.getString("cancelado_motivo"), fechaHora(rs, "creado"));
	}

	@Override
	public List<CambioTurno> listar() {
		return jdbcTemplate.query("SELECT * FROM checador_cambios_turno WHERE activo = TRUE ORDER BY fecha, id", this::mapear);
	}

	@Override
	public Optional<CambioTurno> buscar(int id) {
		return jdbcTemplate.query("SELECT * FROM checador_cambios_turno WHERE id = ? AND activo = TRUE", this::mapear, id).stream().findFirst();
	}

	@Override
	public int crear(CambioTurno c) {
		return (int) insertar("INSERT INTO checador_cambios_turno (fecha, tipo, personal_id, cubre_id, entrada, salida, comida_min, fecha_descanso, "
				+ "devuelve_id, goce, motivo, solicito, autorizo, creado_por) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
				c.getFecha(), c.getTipo(), c.getPersonal_id(), c.getCubre_id(), c.getEntrada(), c.getSalida(), c.getComida_min(), c.getFecha_descanso(),
				c.getDevuelve_id(), c.getGoce(), c.getMotivo(), c.getSolicito(), c.getAutorizo(), usuario());
	}

	@Override
	public void cancelar(int id, String motivo) {
		jdbcTemplate.update("UPDATE checador_cambios_turno SET cancelado = TRUE, cancelado_motivo = ?, " + MODIFICADO + " WHERE id = ?", motivo,
				usuario(), id);
	}
}
