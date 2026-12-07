package com.checador.POJO;

import java.util.LinkedHashMap;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Horario semanal. dias = { 0..6 : HorarioDia | null } (0 = domingo). Los roles de turnos se guardan
 * como horarios con clave R-MMDMMMM y origen = ROL.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Horario {
	private Integer id;
	private String clave;
	private String nombre;
	private Boolean comidaCuentaJornada;
	private String origen; // MANUAL | ROL
	private Boolean activo;
	private Map<Integer, HorarioDia> dias = new LinkedHashMap<>();
}
