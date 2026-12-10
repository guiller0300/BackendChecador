package com.checador.POJO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Renglón de reportes/faltas_permisos.jrxml: una falta o un permiso de una persona; los totales vienen repetidos. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FilaFaltaPermiso {
	private Integer personaId;
	private String numero;
	private String nombre;
	private String puesto;
	private String departamento;

	private String fecha;
	private String programado;
	private String tipo;
	private String forma;
	private String conceptos;
	private String conGoce;
	private String sinGoce;
	private String trabajo;
	private String detalle;
	/** 1 = falta (se resalta); 2 = falta con aviso del art. 47 fr. X (se resalta más). */
	@Builder.Default private Integer resalta = 0;

	private String totales;
}
