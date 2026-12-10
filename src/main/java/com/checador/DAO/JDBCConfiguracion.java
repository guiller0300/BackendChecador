package com.checador.DAO;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Repository;

import com.checador.POJO.ConceptoPermiso;
import com.checador.POJO.Empresa;
import com.checador.POJO.Festivo;
import com.checador.POJO.LimiteLey;

@Repository
public class JDBCConfiguracion extends BaseJDBC implements ConfiguracionDAO {

	// ---------- Empresa ----------
	@Override
	public Empresa empresa() {
		return jdbcTemplate.query("SELECT * FROM checador_empresa WHERE id = 1 AND activo = TRUE",
				(rs, i) -> new Empresa(rs.getString("razon_social"), rs.getString("rfc"), rs.getString("registro_patronal"),
						rs.getString("domicilio"), rs.getString("ciudad"), rs.getString("representante"), rs.getString("cargo_representante")))
				.stream().findFirst().orElseGet(Empresa::new);
	}

	@Override
	public void guardarEmpresa(Empresa e) {
		Object[] datos = { e.getRazon_social(), e.getRfc(), e.getRegistro_patronal(), e.getDomicilio(), e.getCiudad(), e.getRepresentante(),
				e.getCargo_representante() };
		Object[] conUsuario = Arrays.copyOf(datos, datos.length + 1);
		conUsuario[datos.length] = usuario();
		int n = jdbcTemplate.update("UPDATE checador_empresa SET razon_social = ?, rfc = ?, registro_patronal = ?, domicilio = ?, ciudad = ?, "
				+ "representante = ?, cargo_representante = ?, activo = TRUE, " + MODIFICADO + " WHERE id = 1", conUsuario);
		if (n == 0) {
			jdbcTemplate.update("INSERT INTO checador_empresa (razon_social, rfc, registro_patronal, domicilio, ciudad, representante, "
					+ "cargo_representante, creado_por, id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1)", conUsuario);
		}
	}

	// ---------- Reglas ----------
	@Override
	public Map<String, String> reglas() {
		Map<String, String> m = new LinkedHashMap<>();
		jdbcTemplate.query("SELECT clave, valor FROM checador_reglas WHERE activo = TRUE ORDER BY clave", rs -> {
			m.put(rs.getString("clave"), rs.getString("valor"));
		});
		return m;
	}

	@Override
	public void reemplazarReglas(Map<String, String> reglasJson) {
		Map<String, Fila<String>> actuales = new LinkedHashMap<>();
		jdbcTemplate.query("SELECT clave, valor, activo FROM checador_reglas",
				rs -> { actuales.put(rs.getString("clave"), new Fila<>(rs.getString("valor"), rs.getBoolean("activo"))); });
		sincronizar(actuales, reglasJson,
				(k, v) -> jdbcTemplate.update("INSERT INTO checador_reglas (clave, valor, creado_por) VALUES (?, ?, ?)", k, v, usuario()),
				(k, v) -> jdbcTemplate.update("UPDATE checador_reglas SET valor = ?, activo = TRUE, " + MODIFICADO + " WHERE clave = ?", v, usuario(), k),
				k -> desactivar("checador_reglas", "clave = ?", k));
	}

	// ---------- Límites de ley ----------
	@Override
	public List<LimiteLey> limitesLey() {
		return jdbcTemplate.query("SELECT * FROM checador_limites_ley WHERE activo = TRUE ORDER BY anio",
				(rs, i) -> limite(rs));
	}

	private static LimiteLey limite(ResultSet rs) throws SQLException {
		return new LimiteLey(rs.getInt("anio"), rs.getInt("horas"), rs.getInt("extra_doble_semana"), rs.getInt("extra_max_dia"),
				rs.getInt("extra_max_dias"), rs.getInt("extra_triple_max_semana"), rs.getInt("jornada_max_dia"));
	}

	@Override
	public void reemplazarLimitesLey(List<LimiteLey> limites) {
		Map<Integer, LimiteLey> nuevos = new LinkedHashMap<>();
		for (LimiteLey l : limites) {
			nuevos.put(l.getAnio(), new LimiteLey(l.getAnio(), l.getHoras(), l.getExtraDobleSemana(), valor(l.getExtraMaxDia(), 4),
					valor(l.getExtraMaxDias(), 4), valor(l.getExtraTripleMaxSemana(), 4), valor(l.getJornadaMaxDia(), 12)));
		}
		Map<Integer, Fila<LimiteLey>> actuales = new LinkedHashMap<>();
		jdbcTemplate.query("SELECT * FROM checador_limites_ley", rs -> {
			actuales.put(rs.getInt("anio"), new Fila<>(limite(rs), rs.getBoolean("activo")));
		});
		sincronizar(actuales, nuevos,
				(anio, l) -> jdbcTemplate.update("INSERT INTO checador_limites_ley (horas, extra_doble_semana, extra_max_dia, extra_max_dias, "
						+ "extra_triple_max_semana, jornada_max_dia, anio, creado_por) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
						l.getHoras(), l.getExtraDobleSemana(), l.getExtraMaxDia(), l.getExtraMaxDias(), l.getExtraTripleMaxSemana(),
						l.getJornadaMaxDia(), anio, usuario()),
				(anio, l) -> jdbcTemplate.update("UPDATE checador_limites_ley SET horas = ?, extra_doble_semana = ?, extra_max_dia = ?, "
						+ "extra_max_dias = ?, extra_triple_max_semana = ?, jornada_max_dia = ?, activo = TRUE, " + MODIFICADO + " WHERE anio = ?",
						l.getHoras(), l.getExtraDobleSemana(), l.getExtraMaxDia(), l.getExtraMaxDias(), l.getExtraTripleMaxSemana(),
						l.getJornadaMaxDia(), usuario(), anio),
				anio -> desactivar("checador_limites_ley", "anio = ?", anio));
	}

	private static int valor(Integer v, int porDefecto) {
		return v == null ? porDefecto : v;
	}

	// ---------- Festivos ----------
	@Override
	public List<Festivo> festivos() {
		return jdbcTemplate.query("SELECT * FROM checador_festivos WHERE activo = TRUE ORDER BY fecha", (rs, i) -> new Festivo(fecha(rs, "fecha"), rs.getString("nombre")));
	}

	@Override
	public void reemplazarFestivos(List<Festivo> festivos) {
		Map<LocalDate, String> nuevos = new LinkedHashMap<>();
		festivos.forEach(f -> nuevos.put(f.getFecha(), f.getNombre()));
		Map<LocalDate, Fila<String>> actuales = new LinkedHashMap<>();
		jdbcTemplate.query("SELECT fecha, nombre, activo FROM checador_festivos",
				rs -> { actuales.put(fecha(rs, "fecha"), new Fila<>(rs.getString("nombre"), rs.getBoolean("activo"))); });
		sincronizar(actuales, nuevos,
				(f, nombre) -> jdbcTemplate.update("INSERT INTO checador_festivos (fecha, nombre, creado_por) VALUES (?, ?, ?)", f, nombre, usuario()),
				(f, nombre) -> jdbcTemplate.update("UPDATE checador_festivos SET nombre = ?, activo = TRUE, " + MODIFICADO + " WHERE fecha = ?",
						nombre, usuario(), f),
				f -> desactivar("checador_festivos", "fecha = ?", f));
	}

	// ---------- Conceptos de permiso ----------
	@Override
	public List<ConceptoPermiso> conceptosPermiso() {
		return jdbcTemplate.query("SELECT * FROM checador_conceptos_permiso ORDER BY id",
				(rs, i) -> new ConceptoPermiso(rs.getInt("id"), rs.getString("clave"), rs.getString("nombre"), booleano(rs, "pagado"),
						booleano(rs, "cuenta_trabajado"), decimal(rs, "max_horas"), decimal(rs, "horas_mes"), decimal(rs, "horas_anio"),
						entero(rs, "veces_mes"), entero(rs, "veces_anio"), entero(rs, "excedente_id"), rs.getString("tipo_sugerido"),
						booleano(rs, "requiere_comprobante"), booleano(rs, "activo")));
	}

	@Override
	public void insertarConcepto(ConceptoPermiso c) {
		jdbcTemplate.update("INSERT INTO checador_conceptos_permiso (clave, nombre, pagado, cuenta_trabajado, max_horas, horas_mes, horas_anio, "
				+ "veces_mes, veces_anio, excedente_id, tipo_sugerido, requiere_comprobante, activo, creado_por, id) "
				+ "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", parametros(c));
	}

	@Override
	public void actualizarConcepto(ConceptoPermiso c) {
		jdbcTemplate.update("UPDATE checador_conceptos_permiso SET clave = ?, nombre = ?, pagado = ?, cuenta_trabajado = ?, max_horas = ?, "
				+ "horas_mes = ?, horas_anio = ?, veces_mes = ?, veces_anio = ?, excedente_id = ?, tipo_sugerido = ?, requiere_comprobante = ?, "
				+ "activo = ?, " + MODIFICADO + " WHERE id = ?", parametros(c));
	}

	private static Object[] parametros(ConceptoPermiso c) {
		return new Object[] { c.getClave(), c.getNombre(), siNo(c.getPagado(), false), siNo(c.getCuentaTrabajado(), false), c.getMaxHoras(),
				c.getHorasMes(), c.getHorasAnio(), c.getVecesMes(), c.getVecesAnio(), c.getExcedenteId(), c.getTipoSugerido(),
				siNo(c.getRequiereComprobante(), false), siNo(c.getActivo(), true), usuario(), c.getId() };
	}

	@Override
	public void eliminarConcepto(int id) {
		// En conceptos activo = 0 ya era "dado de baja": el concepto quitado se queda en la lista como inactivo.
		jdbcTemplate.update("UPDATE checador_conceptos_permiso SET excedente_id = NULL, " + MODIFICADO + " WHERE excedente_id = ?", usuario(), id);
		desactivar("checador_conceptos_permiso", "id = ?", id);
	}
}
