package com.checador.DAO;

import java.time.LocalDateTime;
import java.util.List;

import com.checador.POJO.Checada;
import com.checador.POJO.Marca;

public interface MarcasDAO {
	/** Inserta la checada cruda; regresa false si ya existía (mismo reloj, persona y segundo). */
	boolean insertar(Marca m);
	/** Checadas de personal registrado con fecha_hora en [desde, hastaExclusivo). */
	List<Checada> checadas(LocalDateTime desde, LocalDateTime hastaExclusivo);
}
