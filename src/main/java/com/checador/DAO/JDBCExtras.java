package com.checador.DAO;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.checador.POJO.AutorizacionExtra;

@Repository
public class JDBCExtras extends BaseJDBC implements ExtrasDAO {

	private AutorizacionExtra mapear(ResultSet rs, int i) throws SQLException {
		AutorizacionExtra a = new AutorizacionExtra();
		a.setId(rs.getInt("id"));
		a.setPersonal_id(rs.getInt("personal_id"));
		a.setFecha(fecha(rs, "fecha"));
		a.setMinutos(entero(rs, "minutos"));
		a.setMotivo(rs.getString("motivo"));
		a.setAutorizo(rs.getString("autorizo"));
		a.setAceptacion(rs.getString("aceptacion"));
		a.setAceptacion_fecha(fechaHora(rs, "aceptacion_fecha"));
		a.setAceptacion_medio(rs.getString("aceptacion_medio"));
		a.setAceptacion_nota(rs.getString("aceptacion_nota"));
		return a;
	}

	@Override
	public List<AutorizacionExtra> listar(LocalDate desde, LocalDate hasta) {
		return jdbcTemplate.query("SELECT * FROM checador_autorizaciones_extra WHERE fecha BETWEEN ? AND ? ORDER BY fecha, personal_id",
				this::mapear, desde, hasta);
	}

	@Override
	public Optional<AutorizacionExtra> buscar(int id) {
		return jdbcTemplate.query("SELECT * FROM checador_autorizaciones_extra WHERE id = ?", this::mapear, id).stream().findFirst();
	}

	@Override
	public Optional<AutorizacionExtra> buscarPorPersonaFecha(int personalId, LocalDate fecha) {
		return jdbcTemplate.query("SELECT * FROM checador_autorizaciones_extra WHERE personal_id = ? AND fecha = ?", this::mapear, personalId, fecha)
				.stream().findFirst();
	}

	@Override
	public int crear(AutorizacionExtra a) {
		return (int) insertar("INSERT INTO checador_autorizaciones_extra (personal_id, fecha, minutos, motivo, autorizo) VALUES (?, ?, ?, ?, ?)",
				a.getPersonal_id(), a.getFecha(), a.getMinutos(), a.getMotivo(), a.getAutorizo());
	}

	@Override
	public void actualizar(AutorizacionExtra a) {
		jdbcTemplate.update("UPDATE checador_autorizaciones_extra SET personal_id = ?, fecha = ?, minutos = ?, motivo = ?, autorizo = ? WHERE id = ?",
				a.getPersonal_id(), a.getFecha(), a.getMinutos(), a.getMotivo(), a.getAutorizo(), a.getId());
	}

	@Override
	public void guardarAceptacion(AutorizacionExtra a) {
		jdbcTemplate.update("UPDATE checador_autorizaciones_extra SET aceptacion = ?, aceptacion_fecha = ?, aceptacion_medio = ?, aceptacion_nota = ? WHERE id = ?",
				a.getAceptacion(), a.getAceptacion_fecha(), a.getAceptacion_medio(), a.getAceptacion_nota(), a.getId());
	}

	@Override
	public void eliminar(int id) {
		jdbcTemplate.update("DELETE FROM checador_autorizaciones_extra WHERE id = ?", id);
	}
}
