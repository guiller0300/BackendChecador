package com.checador.POJO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Renglón de reportes/descansos_festivos.jrxml: un día de una persona; los totales de la persona vienen repetidos. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FilaDescansoFestivo {
	private Integer personaId;
	private String numero;
	private String nombre;
	private String puesto;
	private String departamento;

	private String fecha;
	private String programado;
	private String entrada;
	private String salida;
	private String trabajado;
	private String checadas;
	private String conceptos;
	private String incidencias;
	/** 1 si pasa de 6 días seguidos sin descanso (art. 69), para resaltarlo. */
	@Builder.Default private Integer sinDescanso = 0;

	private String totales;
}
