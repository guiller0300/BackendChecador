package com.checador.DAO;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.checador.POJO.Permiso;
import com.checador.POJO.PermisoParte;

@Repository
public class JDBCPermisos extends BaseJDBC implements PermisosDAO {

	private Permiso mapear(ResultSet rs, int i) throws SQLException {
		return new Permiso(rs.getInt("id"), rs.getInt("personal_id"), fecha(rs, "fecha"), rs.getString("tipo"), hora(rs, "hora"),
				hora(rs, "hasta"), entero(rs, "minutos"), new ArrayList<>(), rs.getString("motivo"));
	}

	/** Agrega las partes (concepto, minutos) a los permisos con un solo query. */
	private List<Permiso> conPartes(List<Permiso> permisos, String filtro, Object... params) {
		if (permisos.isEmpty()) return permisos;
		Map<Integer, Permiso> porId = new LinkedHashMap<>();
		permisos.forEach(p -> porId.put(p.getId(), p));
		jdbcTemplate.query("SELECT pp.* FROM checador_permisos_partes pp JOIN checador_permisos p ON p.id = pp.permiso_id "
				+ filtro + " ORDER BY pp.permiso_id, pp.concepto_id", rs -> {
					Permiso p = porId.get(rs.getInt("permiso_id"));
					if (p != null) p.getPartes().add(new PermisoParte(rs.getInt("concepto_id"), rs.getInt("minutos")));
				}, params);
		return permisos;
	}

	@Override
	public List<Permiso> listar(LocalDate desde, LocalDate hasta) {
		String filtro = "WHERE p.fecha BETWEEN ? AND ?";
		List<Permiso> l = jdbcTemplate.query("SELECT p.* FROM checador_permisos p " + filtro + " ORDER BY p.fecha, p.personal_id, p.id",
				this::mapear, desde, hasta);
		return conPartes(l, filtro, desde, hasta);
	}

	@Override
	public Optional<Permiso> buscar(int id) {
		String filtro = "WHERE p.id = ?";
		List<Permiso> l = jdbcTemplate.query("SELECT p.* FROM checador_permisos p " + filtro, this::mapear, id);
		return conPartes(l, filtro, id).stream().findFirst();
	}

	@Override
	public int crear(Permiso p) {
		int id = (int) insertar("INSERT INTO checador_permisos (personal_id, fecha, tipo, hora, hasta, minutos, motivo) VALUES (?, ?, ?, ?, ?, ?, ?)",
				p.getPersonal_id(), p.getFecha(), p.getTipo(), p.getHora(), p.getHasta(), p.getMinutos(), p.getMotivo());
		guardarPartes(id, p.getPartes());
		return id;
	}

	@Override
	public void actualizar(Permiso p) {
		jdbcTemplate.update("UPDATE checador_permisos SET personal_id = ?, fecha = ?, tipo = ?, hora = ?, hasta = ?, minutos = ?, motivo = ? WHERE id = ?",
				p.getPersonal_id(), p.getFecha(), p.getTipo(), p.getHora(), p.getHasta(), p.getMinutos(), p.getMotivo(), p.getId());
		jdbcTemplate.update("DELETE FROM checador_permisos_partes WHERE permiso_id = ?", p.getId());
		guardarPartes(p.getId(), p.getPartes());
	}

	private void guardarPartes(int permisoId, List<PermisoParte> partes) {
		if (partes == null) return;
		// Si llegan dos partes al mismo concepto se suman (la llave es permiso + concepto).
		Map<Integer, Integer> suma = new LinkedHashMap<>();
		for (PermisoParte pp : partes) {
			if (pp == null || pp.getConcepto_id() == null || pp.getMinutos() == null) continue;
			suma.merge(pp.getConcepto_id(), pp.getMinutos(), Integer::sum);
		}
		suma.forEach((concepto, minutos) -> jdbcTemplate.update(
				"INSERT INTO checador_permisos_partes (permiso_id, concepto_id, minutos) VALUES (?, ?, ?)", permisoId, concepto, minutos));
	}

	@Override
	public void eliminar(int id) {
		jdbcTemplate.update("DELETE FROM checador_permisos_partes WHERE permiso_id = ?", id);
		jdbcTemplate.update("DELETE FROM checador_permisos WHERE id = ?", id);
	}

	@Override
	public boolean conceptoEnUso(int conceptoId) {
		Integer n = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM checador_permisos_partes WHERE concepto_id = ?", Integer.class, conceptoId);
		return n != null && n > 0;
	}
}
