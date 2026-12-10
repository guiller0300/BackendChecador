package com.checador.DAO;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.checador.POJO.Personal;

@Repository
public class JDBCPersonal extends BaseJDBC implements PersonalDAO {

	private Personal mapear(ResultSet rs, int i) throws SQLException {
		return new Personal(rs.getInt("id"), rs.getString("numero"), rs.getString("nombre"), rs.getString("departamento"),
				booleano(rs, "activo"), rs.getString("puesto"), fecha(rs, "fecha_ingreso"), rs.getBigDecimal("salario_diario"));
	}

	@Override
	public List<Personal> listar() {
		return jdbcTemplate.query("SELECT * FROM checador_personal ORDER BY nombre", this::mapear);
	}

	@Override
	public Optional<Personal> buscar(int id) {
		return jdbcTemplate.query("SELECT * FROM checador_personal WHERE id = ?", this::mapear, id).stream().findFirst();
	}

	@Override
	public Map<String, Integer> idsPorNumero() {
		Map<String, Integer> m = new HashMap<>();
		jdbcTemplate.query("SELECT id, numero FROM checador_personal", rs -> {
			m.put(rs.getString("numero"), rs.getInt("id"));
		});
		return m;
	}

	@Override
	public int crear(Personal p) {
		return (int) insertar("INSERT INTO checador_personal (numero, nombre, departamento, activo, puesto, fecha_ingreso, salario_diario, "
				+ "creado_por) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
				p.getNumero(), p.getNombre(), p.getDepartamento(), siNo(p.getActivo(), true), p.getPuesto(), p.getFecha_ingreso(),
				p.getSalario_diario(), usuario());
	}

	@Override
	public void actualizar(Personal p) {
		jdbcTemplate.update("UPDATE checador_personal SET numero = ?, nombre = ?, departamento = ?, activo = ?, puesto = ?, "
				+ "fecha_ingreso = ?, salario_diario = ?, " + MODIFICADO + " WHERE id = ?",
				p.getNumero(), p.getNombre(), p.getDepartamento(), siNo(p.getActivo(), true), p.getPuesto(), p.getFecha_ingreso(),
				p.getSalario_diario(), usuario(), p.getId());
	}
}
