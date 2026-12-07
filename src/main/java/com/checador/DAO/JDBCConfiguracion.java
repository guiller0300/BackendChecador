package com.checador.DAO;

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
		return jdbcTemplate.query("SELECT * FROM checador_empresa WHERE id = 1",
				(rs, i) -> new Empresa(rs.getString("razon_social"), rs.getString("rfc"), rs.getString("registro_patronal"),
						rs.getString("domicilio"), rs.getString("ciudad"), rs.getString("representante"), rs.getString("cargo_representante")))
				.stream().findFirst().orElseGet(Empresa::new);
	}

	@Override
	public void guardarEmpresa(Empresa e) {
		Object[] datos = { e.getRazon_social(), e.getRfc(), e.getRegistro_patronal(), e.getDomicilio(), e.getCiudad(), e.getRepresentante(),
				e.getCargo_representante() };
		int n = jdbcTemplate.update("UPDATE checador_empresa SET razon_social = ?, rfc = ?, registro_patronal = ?, domicilio = ?, ciudad = ?, "
				+ "representante = ?, cargo_representante = ? WHERE id = 1", datos);
		if (n == 0) {
			jdbcTemplate.update("INSERT INTO checador_empresa (razon_social, rfc, registro_patronal, domicilio, ciudad, representante, "
					+ "cargo_representante, id) VALUES (?, ?, ?, ?, ?, ?, ?, 1)", datos);
		}
	}

	// ---------- Reglas ----------
	@Override
	public Map<String, String> reglas() {
		Map<String, String> m = new LinkedHashMap<>();
		jdbcTemplate.query("SELECT clave, valor FROM checador_reglas ORDER BY clave", rs -> {
			m.put(rs.getString("clave"), rs.getString("valor"));
		});
		return m;
	}

	@Override
	public void reemplazarReglas(Map<String, String> reglasJson) {
		jdbcTemplate.update("DELETE FROM checador_reglas");
		reglasJson.forEach((k, v) -> jdbcTemplate.update("INSERT INTO checador_reglas (clave, valor) VALUES (?, ?)", k, v));
	}

	// ---------- Límites de ley ----------
	@Override
	public List<LimiteLey> limitesLey() {
		return jdbcTemplate.query("SELECT * FROM checador_limites_ley ORDER BY anio",
				(rs, i) -> new LimiteLey(rs.getInt("anio"), rs.getInt("horas"), rs.getInt("extra_doble_semana"), rs.getInt("extra_max_dia"),
						rs.getInt("extra_max_dias"), rs.getInt("extra_triple_max_semana"), rs.getInt("jornada_max_dia")));
	}

	@Override
	public void reemplazarLimitesLey(List<LimiteLey> limites) {
		jdbcTemplate.update("DELETE FROM checador_limites_ley");
		for (LimiteLey l : limites) {
			jdbcTemplate.update("INSERT INTO checador_limites_ley (anio, horas, extra_doble_semana, extra_max_dia, extra_max_dias, "
					+ "extra_triple_max_semana, jornada_max_dia) VALUES (?, ?, ?, ?, ?, ?, ?)",
					l.getAnio(), l.getHoras(), l.getExtraDobleSemana(), valor(l.getExtraMaxDia(), 4), valor(l.getExtraMaxDias(), 4),
					valor(l.getExtraTripleMaxSemana(), 4), valor(l.getJornadaMaxDia(), 12));
		}
	}

	private static int valor(Integer v, int porDefecto) {
		return v == null ? porDefecto : v;
	}

	// ---------- Festivos ----------
	@Override
	public List<Festivo> festivos() {
		return jdbcTemplate.query("SELECT * FROM checador_festivos ORDER BY fecha", (rs, i) -> new Festivo(fecha(rs, "fecha"), rs.getString("nombre")));
	}

	@Override
	public void reemplazarFestivos(List<Festivo> festivos) {
		jdbcTemplate.update("DELETE FROM checador_festivos");
		for (Festivo f : festivos) {
			jdbcTemplate.update("INSERT INTO checador_festivos (fecha, nombre) VALUES (?, ?)", f.getFecha(), f.getNombre());
		}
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
				+ "veces_mes, veces_anio, excedente_id, tipo_sugerido, requiere_comprobante, activo, id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
				parametros(c));
	}

	@Override
	public void actualizarConcepto(ConceptoPermiso c) {
		jdbcTemplate.update("UPDATE checador_conceptos_permiso SET clave = ?, nombre = ?, pagado = ?, cuenta_trabajado = ?, max_horas = ?, "
				+ "horas_mes = ?, horas_anio = ?, veces_mes = ?, veces_anio = ?, excedente_id = ?, tipo_sugerido = ?, requiere_comprobante = ?, "
				+ "activo = ? WHERE id = ?", parametros(c));
	}

	private static Object[] parametros(ConceptoPermiso c) {
		return new Object[] { c.getClave(), c.getNombre(), siNo(c.getPagado(), false), siNo(c.getCuentaTrabajado(), false), c.getMaxHoras(),
				c.getHorasMes(), c.getHorasAnio(), c.getVecesMes(), c.getVecesAnio(), c.getExcedenteId(), c.getTipoSugerido(),
				siNo(c.getRequiereComprobante(), false), siNo(c.getActivo(), true), c.getId() };
	}

	@Override
	public void eliminarConcepto(int id) {
		jdbcTemplate.update("UPDATE checador_conceptos_permiso SET excedente_id = NULL WHERE excedente_id = ?", id);
		jdbcTemplate.update("DELETE FROM checador_conceptos_permiso WHERE id = ?", id);
	}
}
