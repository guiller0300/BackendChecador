package com.checador.DAO;

import java.util.List;

import org.springframework.stereotype.Repository;

import com.checador.POJO.Turno;

@Repository
public class JDBCTurnos extends BaseJDBC implements TurnosDAO {

	@Override
	public List<Turno> listar() {
		return jdbcTemplate.query("SELECT * FROM checador_turnos ORDER BY orden, clave",
				(rs, i) -> new Turno(rs.getString("clave"), rs.getString("nombre"), hora(rs, "entrada"), hora(rs, "salida"),
						entero(rs, "comida_min"), rs.getString("color")));
	}

	@Override
	public void reemplazar(List<Turno> turnos) {
		jdbcTemplate.update("DELETE FROM checador_turnos");
		int orden = 1;
		for (Turno t : turnos) {
			jdbcTemplate.update("INSERT INTO checador_turnos (clave, nombre, entrada, salida, comida_min, color, orden) "
					+ "VALUES (?, ?, ?, ?, ?, ?, ?)",
					t.getClave(), t.getNombre(), t.getEntrada(), t.getSalida(),
					t.getComidaMin() == null ? 0 : t.getComidaMin(), t.getColor(), orden++);
		}
	}
}
