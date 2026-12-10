package com.checador.DAO;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import org.springframework.stereotype.Repository;

import com.checador.POJO.EstadoNip;
import com.checador.POJO.FirmaExtra;

@Repository
public class JDBCFirmas extends BaseJDBC implements FirmasDAO {

	private static final String COLUMNAS = "id, autorizacion_id, personal_id, decision, minutos, documento, hash, hash_anterior, equipo, creado";

	private EstadoNip mapearNip(ResultSet rs, int i) throws SQLException {
		return new EstadoNip(rs.getInt("personal_id"), booleano(rs, "cambiar"), entero(rs, "intentos"), fechaHora(rs, "bloqueado_hasta"),
				fechaHora(rs, "actualizado"));
	}

	private FirmaExtra mapear(ResultSet rs, int i) throws SQLException {
		FirmaExtra f = new FirmaExtra();
		f.setId(rs.getLong("id"));
		f.setAutorizacion_id(rs.getInt("autorizacion_id"));
		f.setPersonal_id(rs.getInt("personal_id"));
		f.setDecision(rs.getString("decision"));
		f.setMinutos(entero(rs, "minutos"));
		f.setDocumento(rs.getString("documento"));
		f.setHash(rs.getString("hash"));
		f.setHash_anterior(rs.getString("hash_anterior"));
		f.setEquipo(rs.getString("equipo"));
		f.setCreado(fechaHora(rs, "creado"));
		return f;
	}

	@Override
	public List<EstadoNip> estadosNip() {
		return jdbcTemplate.query("SELECT * FROM checador_nip WHERE activo = TRUE ORDER BY personal_id", this::mapearNip);
	}

	@Override
	public Optional<EstadoNip> estadoNip(int personalId) {
		return jdbcTemplate.query("SELECT * FROM checador_nip WHERE personal_id = ? AND activo = TRUE", this::mapearNip, personalId).stream().findFirst();
	}

	@Override
	public Optional<String> nipHash(int personalId) {
		return jdbcTemplate.queryForList("SELECT nip_hash FROM checador_nip WHERE personal_id = ? AND activo = TRUE", String.class, personalId).stream().findFirst();
	}

	@Override
	public void guardarNip(int personalId, String nipHash, boolean cambiar) {
		LocalDateTime ahora = LocalDateTime.now();
		// Llave = persona: si el NIP estaba quitado (activo = 0) se reactiva la misma fila.
		int n = jdbcTemplate.update("UPDATE checador_nip SET nip_hash = ?, cambiar = ?, intentos = 0, bloqueado_hasta = NULL, actualizado = ?, "
				+ "activo = TRUE, " + MODIFICADO + " WHERE personal_id = ?", nipHash, cambiar, ahora, usuario(), personalId);
		if (n == 0) {
			jdbcTemplate.update("INSERT INTO checador_nip (personal_id, nip_hash, cambiar, intentos, actualizado, creado_por) VALUES (?, ?, ?, 0, ?, ?)",
					personalId, nipHash, cambiar, ahora, usuario());
		}
	}

	@Override
	public void quitarNip(int personalId) {
		desactivar("checador_nip", "personal_id = ?", personalId);
	}

	@Override
	public void registrarIntento(int personalId, int intentos, LocalDateTime bloqueadoHasta) {
		jdbcTemplate.update("UPDATE checador_nip SET intentos = ?, bloqueado_hasta = ? WHERE personal_id = ?", intentos, bloqueadoHasta, personalId);
	}

	@Override
	public long insertar(FirmaExtra f, byte[] png, String trazos) {
		return insertar("INSERT INTO checador_firmas_extra (autorizacion_id, personal_id, decision, minutos, documento, hash, hash_anterior, "
				+ "firma_png, trazos, equipo, creado, creado_por) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
				f.getAutorizacion_id(), f.getPersonal_id(), f.getDecision(), f.getMinutos(), f.getDocumento(), f.getHash(), f.getHash_anterior(),
				png, trazos, f.getEquipo(), f.getCreado(), usuario());
	}

	@Override
	public Optional<String> ultimoHash() {
		return jdbcTemplate.queryForList("SELECT hash FROM checador_firmas_extra ORDER BY id DESC LIMIT 1", String.class).stream().findFirst();
	}

	@Override
	public Optional<FirmaExtra> buscar(long id) {
		return jdbcTemplate.query("SELECT " + COLUMNAS + " FROM checador_firmas_extra WHERE id = ?", this::mapear, id).stream().findFirst();
	}

	@Override
	public List<FirmaExtra> porAutorizacion(int autorizacionId) {
		return jdbcTemplate.query("SELECT " + COLUMNAS + " FROM checador_firmas_extra WHERE autorizacion_id = ? AND activo = TRUE ORDER BY id", this::mapear,
				autorizacionId);
	}

	@Override
	public Optional<byte[]> imagen(long id) {
		return jdbcTemplate.query("SELECT firma_png FROM checador_firmas_extra WHERE id = ?", (rs, i) -> rs.getBytes(1), id).stream().findFirst();
	}

	@Override
	public void recorrer(Consumer<Completa> porFila) {
		jdbcTemplate.query("SELECT " + COLUMNAS + ", firma_png, trazos FROM checador_firmas_extra ORDER BY id", rs -> {
			porFila.accept(new Completa(mapear(rs, 0), rs.getBytes("firma_png"), rs.getString("trazos")));
		});
	}

	@Override
	public List<Integer> autorizacionesSinFirma() {
		return jdbcTemplate.queryForList("SELECT a.id FROM checador_autorizaciones_extra a LEFT JOIN checador_firmas_extra f "
				+ "ON f.id = a.aceptacion_firma_id WHERE a.activo = TRUE AND a.aceptacion_firma_id IS NOT NULL AND f.id IS NULL ORDER BY a.id", Integer.class);
	}
}
