package com.checador.DAO;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.checador.POJO.Horario;
import com.checador.POJO.HorarioDia;

@Repository
public class JDBCHorarios extends BaseJDBC implements HorariosDAO {

	private Horario mapear(ResultSet rs, int i) throws SQLException {
		Horario h = new Horario();
		h.setId(rs.getInt("id"));
		h.setClave(rs.getString("clave"));
		h.setNombre(rs.getString("nombre"));
		h.setComidaCuentaJornada(booleano(rs, "comida_cuenta_jornada"));
		h.setOrigen(rs.getString("origen"));
		h.setActivo(booleano(rs, "activo"));
		Map<Integer, HorarioDia> dias = new LinkedHashMap<>();
		for (int d = 0; d < 7; d++) dias.put(d, null);
		h.setDias(dias);
		return h;
	}

	/** Llena los días de los horarios dados (una sola consulta). */
	private List<Horario> conDias(List<Horario> horarios, String filtro, Object... params) {
		if (horarios.isEmpty()) return horarios;
		Map<Integer, Horario> porId = new LinkedHashMap<>();
		horarios.forEach(h -> porId.put(h.getId(), h));
		jdbcTemplate.query("SELECT * FROM checador_horarios_dias " + filtro, rs -> {
			Horario h = porId.get(rs.getInt("horario_id"));
			if (h != null) {
				h.getDias().put(rs.getInt("dia_semana"), new HorarioDia(hora(rs, "entrada"), hora(rs, "salida"), entero(rs, "comida_min")));
			}
		}, params);
		return horarios;
	}

	@Override
	public List<Horario> listar() {
		return conDias(jdbcTemplate.query("SELECT * FROM checador_horarios ORDER BY clave", this::mapear), "");
	}

	@Override
	public Optional<Horario> buscar(int id) {
		List<Horario> l = jdbcTemplate.query("SELECT * FROM checador_horarios WHERE id = ?", this::mapear, id);
		return conDias(l, "WHERE horario_id = ?", id).stream().findFirst();
	}

	@Override
	public Optional<Horario> buscarPorClave(String clave) {
		List<Horario> l = jdbcTemplate.query("SELECT * FROM checador_horarios WHERE clave = ?", this::mapear, clave);
		return l.isEmpty() ? Optional.empty() : buscar(l.get(0).getId());
	}

	@Override
	public int crear(Horario h) {
		int id = (int) insertar("INSERT INTO checador_horarios (clave, nombre, comida_cuenta_jornada, origen, activo) VALUES (?, ?, ?, ?, ?)",
				h.getClave(), h.getNombre(), siNo(h.getComidaCuentaJornada(), false), h.getOrigen(), siNo(h.getActivo(), true));
		guardarDias(id, h.getDias());
		return id;
	}

	@Override
	public void actualizar(Horario h) {
		jdbcTemplate.update("UPDATE checador_horarios SET clave = ?, nombre = ?, comida_cuenta_jornada = ?, origen = ?, activo = ? WHERE id = ?",
				h.getClave(), h.getNombre(), siNo(h.getComidaCuentaJornada(), false), h.getOrigen(), siNo(h.getActivo(), true), h.getId());
		jdbcTemplate.update("DELETE FROM checador_horarios_dias WHERE horario_id = ?", h.getId());
		guardarDias(h.getId(), h.getDias());
	}

	private void guardarDias(int horarioId, Map<Integer, HorarioDia> dias) {
		if (dias == null) return;
		dias.forEach((dia, d) -> {
			if (d == null || d.getEntrada() == null || d.getSalida() == null) return; // descanso
			jdbcTemplate.update("INSERT INTO checador_horarios_dias (horario_id, dia_semana, entrada, salida, comida_min) VALUES (?, ?, ?, ?, ?)",
					horarioId, dia, d.getEntrada(), d.getSalida(), d.getComidaMin() == null ? 0 : d.getComidaMin());
		});
	}
}
