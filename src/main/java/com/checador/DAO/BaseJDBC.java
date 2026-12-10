package com.checador.DAO;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import com.checador.config.UsuarioActual;

/**
 * Utilerías comunes de los DAO (JdbcTemplate, igual que en el ERP).
 *
 * Auditoría (V10): todas las tablas llevan activo, creado, creado_por, modificado y modificado_por. Al insertar se
 * manda creado_por = usuario(); al actualizar se agrega MODIFICADO con usuario(); al borrar se usa desactivar().
 */
public abstract class BaseJDBC {

	/** Para el SET de un UPDATE (columna = ?, ..., MODIFICADO); su parámetro es usuario(). */
	protected static final String MODIFICADO = "modificado = CURRENT_TIMESTAMP, modificado_por = ?";

	/** Quién hace la petición (el usuario con sesión, ver UsuarioActual) o null. */
	protected static Integer usuario() {
		return UsuarioActual.id();
	}

	/** Borrado lógico: activo = 0 en las filas vigentes que cumplen el filtro. */
	protected int desactivar(String tabla, String filtro, Object... params) {
		Object[] todos = new Object[params.length + 1];
		todos[0] = usuario();
		System.arraycopy(params, 0, todos, 1, params.length);
		return jdbcTemplate.update("UPDATE " + tabla + " SET activo = FALSE, " + MODIFICADO + " WHERE (" + filtro + ") AND activo = TRUE", todos);
	}

	/** Fila guardada con su valor comparable y si está vigente. */
	protected record Fila<V>(V valor, boolean activo) {}

	/**
	 * Para las tablas que se guardan como lista completa con llave natural (no se puede borrar y volver a insertar: la
	 * fila borrada sigue ocupando la llave). Inserta las nuevas, actualiza (y reactiva) las que cambiaron o estaban en
	 * 0, y marca en 0 las vigentes que ya no vienen. Las que no cambian no se tocan: su modificado sigue siendo el real.
	 */
	protected static <K, V> void sincronizar(Map<K, Fila<V>> actuales, Map<K, V> nuevos, BiConsumer<K, V> insertar, BiConsumer<K, V> actualizar,
			Consumer<K> desactivar) {
		nuevos.forEach((k, v) -> {
			Fila<V> f = actuales.get(k);
			if (f == null) insertar.accept(k, v);
			else if (!f.activo() || !Objects.equals(f.valor(), v)) actualizar.accept(k, v);
		});
		actuales.forEach((k, f) -> {
			if (f.activo() && !nuevos.containsKey(k)) desactivar.accept(k);
		});
	}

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
