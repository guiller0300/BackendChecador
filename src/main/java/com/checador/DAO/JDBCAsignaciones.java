package com.checador.DAO;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.checador.POJO.Asignacion;

@Repository
public class JDBCAsignaciones extends BaseJDBC implements AsignacionesDAO {

	private Asignacion mapear(ResultSet rs, int i) throws SQLException {
		return new Asignacion(rs.getInt("id"), rs.getInt("personal_id"), rs.getInt("horario_id"), fecha(rs, "desde"), fecha(rs, "hasta"));
	}

	@Override
	public List<Asignacion> listar() {
		return jdbcTemplate.query("SELECT * FROM checador_asignaciones WHERE activo = TRUE ORDER BY personal_id, desde", this::mapear);
	}

	@Override
	public List<Asignacion> listarPorPersona(int personalId) {
		return jdbcTemplate.query("SELECT * FROM checador_asignaciones WHERE personal_id = ? AND activo = TRUE ORDER BY desde", this::mapear, personalId);
	}

	@Override
	public int crear(Asignacion a) {
		return (int) insertar("INSERT INTO checador_asignaciones (personal_id, horario_id, desde, hasta, creado_por) VALUES (?, ?, ?, ?, ?)",
				a.getPersonal_id(), a.getHorario_id(), a.getDesde(), a.getHasta(), usuario());
	}

	@Override
	public void cambiarHasta(int id, LocalDate hasta) {
		jdbcTemplate.update("UPDATE checador_asignaciones SET hasta = ?, " + MODIFICADO + " WHERE id = ?", hasta, usuario(), id);
	}

	@Override
	public void eliminar(int id) {
		desactivar("checador_asignaciones", "id = ?", id);
	}
}
