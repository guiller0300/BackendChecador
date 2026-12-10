package com.checador.DAO;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.checador.POJO.Checada;
import com.checador.POJO.Marca;

@Repository
public class JDBCMarcas extends BaseJDBC implements MarcasDAO {

	private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd");
	private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

	@Override
	public boolean insertar(Marca m) {
		// INSERT IGNORE: el equipo reenvía su memoria completa al reconectarse; la llave única evita duplicados.
		return jdbcTemplate.update("INSERT IGNORE INTO checador_marcas (reloj_id, numero_empleado, personal_id, fecha_hora, estado, verificacion) "
				+ "VALUES (?, ?, ?, ?, ?, ?)",
				m.getReloj_id(), m.getNumero_empleado(), m.getPersonal_id(), m.getFecha_hora(), m.getEstado(), m.getVerificacion()) > 0;
	}

	@Override
	public List<Checada> checadas(LocalDateTime desde, LocalDateTime hastaExclusivo) {
		// La persona se resuelve por número al consultar: así cuentan las checadas de alguien que se dio de alta después.
		String sql = "SELECT p.id AS personal_id, m.fecha_hora, m.estado, m.verificacion, m.reloj_id, r.ip "
				+ "FROM checador_marcas m "
				+ "JOIN checador_personal p ON p.numero = m.numero_empleado "
				+ "JOIN checador_relojes r ON r.id = m.reloj_id "
				+ "WHERE m.fecha_hora >= ? AND m.fecha_hora < ? AND m.activo = TRUE "
				+ "ORDER BY m.fecha_hora, p.id";
		return jdbcTemplate.query(sql, (rs, i) -> {
			LocalDateTime fh = fechaHora(rs, "fecha_hora");
			return new Checada(rs.getInt("personal_id"), fh.format(FECHA), fh.format(HORA), rs.getString("ip"),
					rs.getInt("reloj_id"), entero(rs, "estado"), rs.getString("verificacion"));
		}, desde, hastaExclusivo);
	}
}
