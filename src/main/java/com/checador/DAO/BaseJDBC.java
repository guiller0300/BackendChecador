package com.checador.DAO;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

/** Utilerías comunes de los DAO (JdbcTemplate, igual que en el ERP). */
public abstract class BaseJDBC {

	@Autowired
	protected JdbcTemplate jdbcTemplate;

	/** INSERT que regresa el id AUTO_INCREMENT generado. */
	protected long insertar(String sql, Object... params) {
		KeyHolder kh = new GeneratedKeyHolder();
		jdbcTemplate.update(con -> {
			PreparedStatement ps = con.prepareStatement(sql, new String[] { "id" });
			for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
			return ps;
		}, kh);
		return kh.getKey().longValue();
	}

	protected static Integer entero(ResultSet rs, String col) throws SQLException {
		int v = rs.getInt(col);
		return rs.wasNull() ? null : v;
	}

	protected static Double decimal(ResultSet rs, String col) throws SQLException {
		double v = rs.getDouble(col);
		return rs.wasNull() ? null : v;
	}

	protected static Boolean booleano(ResultSet rs, String col) throws SQLException {
		boolean v = rs.getBoolean(col);
		return rs.wasNull() ? null : v;
	}

	protected static LocalDate fecha(ResultSet rs, String col) throws SQLException {
		return rs.getObject(col, LocalDate.class);
	}

	protected static LocalTime hora(ResultSet rs, String col) throws SQLException {
		return rs.getObject(col, LocalTime.class);
	}

	protected static LocalDateTime fechaHora(ResultSet rs, String col) throws SQLException {
		return rs.getObject(col, LocalDateTime.class);
	}

	/** true/false para columnas BOOLEAN NOT NULL (null en el JSON = valor por defecto). */
	protected static boolean siNo(Boolean v, boolean porDefecto) {
		return v == null ? porDefecto : v;
	}
}
