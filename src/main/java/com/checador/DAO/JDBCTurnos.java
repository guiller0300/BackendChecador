package com.checador.DAO;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Repository;

import com.checador.POJO.Turno;

@Repository
public class JDBCTurnos extends BaseJDBC implements TurnosDAO {

	@Override
	public List<Turno> listar() {
		return jdbcTemplate.query("SELECT * FROM checador_turnos WHERE activo = TRUE ORDER BY orden, clave",
				(rs, i) -> new Turno(rs.getString("clave"), rs.getString("nombre"), hora(rs, "entrada"), hora(rs, "salida"),
						entero(rs, "comida_min"), rs.getString("color")));
	}

	@Override
	public void reemplazar(List<Turno> turnos) {
		// Llave = clave: se actualiza el turno que cambia (también de orden) y el que ya no viene se marca en 0.
		Map<String, List<Object>> nuevos = new LinkedHashMap<>();
		int orden = 1;
		for (Turno t : turnos) {
			nuevos.put(t.getClave(), Arrays.asList(t.getNombre(), t.getEntrada(), t.getSalida(), t.getComidaMin() == null ? 0 : t.getComidaMin(),
					t.getColor(), orden++));
		}
		Map<String, Fila<List<Object>>> actuales = new LinkedHashMap<>();
		jdbcTemplate.query("SELECT * FROM checador_turnos", rs -> {
			actuales.put(rs.getString("clave"), new Fila<>(Arrays.asList(rs.getString("nombre"), hora(rs, "entrada"), hora(rs, "salida"),
					rs.getInt("comida_min"), rs.getString("color"), rs.getInt("orden")), rs.getBoolean("activo")));
		});
		sincronizar(actuales, nuevos,
				(clave, v) -> jdbcTemplate.update("INSERT INTO checador_turnos (nombre, entrada, salida, comida_min, color, orden, clave, creado_por) "
						+ "VALUES (?, ?, ?, ?, ?, ?, ?, ?)", v.get(0), v.get(1), v.get(2), v.get(3), v.get(4), v.get(5), clave, usuario()),
				(clave, v) -> jdbcTemplate.update("UPDATE checador_turnos SET nombre = ?, entrada = ?, salida = ?, comida_min = ?, color = ?, orden = ?, "
						+ "activo = TRUE, " + MODIFICADO + " WHERE clave = ?", v.get(0), v.get(1), v.get(2), v.get(3), v.get(4), v.get(5), usuario(), clave),
				clave -> desactivar("checador_turnos", "clave = ?", clave));
	}
}
