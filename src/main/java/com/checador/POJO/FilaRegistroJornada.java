package com.checador.POJO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Renglón de la plantilla reportes/registro_jornada.jrxml: un día de una persona. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FilaRegistroJornada {
	private Integer personaId;
	private String numero;
	private String nombre;
	private String puesto;
	private String departamento;
	private String ingreso;

	private String fecha;
	private String programado;
	private String entrada;
	private String comida;
	private String salida;
	private String trabajado;
	@Builder.Default private Integer trabajadoMin = 0;
	private String estado;
	private String incidencias;
	/** Checadas del día de calendario tal como llegaron del equipo: "05:28 E·R  09:01 SD·R ..." */
	private String checadas;
	@Builder.Default private Integer falta = 0;
	@Builder.Default private Integer retardo = 0;
}
