package com.checador.DAO;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.checador.POJO.Reloj;

@Repository
public class JDBCRelojes extends BaseJDBC implements RelojesDAO {

	private static final String SQL_BASE = "SELECT * FROM checador_relojes ";

	private Reloj mapear(ResultSet rs, int i) throws SQLException {
		return new Reloj(rs.getInt("id"), rs.getString("nombre"), rs.getString("ubicacion"), rs.getString("modelo"),
				rs.getString("serie"), rs.getString("ip"), entero(rs, "puerto"), rs.getString("protocolo"),
				rs.getString("uso"), booleano(rs, "activo"), fechaHora(rs, "ultima_conexion"));
	}

	@Override
	public List<Reloj> listar() {
		return jdbcTemplate.query(SQL_BASE + "ORDER BY id", this::mapear);
	}

	@Override
	public Optional<Reloj> buscar(int id) {
		return jdbcTemplate.query(SQL_BASE + "WHERE id = ?", this::mapear, id).stream().findFirst();
	}

	@Override
	public Optional<Reloj> buscarPorSerie(String serie) {
		return jdbcTemplate.query(SQL_BASE + "WHERE serie = ?", this::mapear, serie).stream().findFirst();
	}

	@Override
	public int crear(Reloj r) {
		return (int) insertar("INSERT INTO checador_relojes (nombre, ubicacion, modelo, serie, ip, puerto, protocolo, uso, activo, creado_por) "
				+ "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
				r.getNombre(), r.getUbicacion(), r.getModelo(), r.getSerie(), r.getIp(), r.getPuerto(), r.getProtocolo(),
				r.getUso(), siNo(r.getActivo(), true), usuario());
	}

	@Override
	public void actualizar(Reloj r) {
		jdbcTemplate.update("UPDATE checador_relojes SET nombre = ?, ubicacion = ?, modelo = ?, serie = ?, ip = ?, puerto = ?, "
				+ "protocolo = ?, uso = ?, activo = ?, " + MODIFICADO + " WHERE id = ?",
				r.getNombre(), r.getUbicacion(), r.getModelo(), r.getSerie(), r.getIp(), r.getPuerto(), r.getProtocolo(),
				r.getUso(), siNo(r.getActivo(), true), usuario(), r.getId());
	}

	@Override
	public void registrarConexion(int id, String ip) {
		jdbcTemplate.update("UPDATE checador_relojes SET ultima_conexion = CURRENT_TIMESTAMP, "
				+ "ip = CASE WHEN ip IS NULL OR ip = '' THEN ? ELSE ip END WHERE id = ?", ip, id);
	}
}
