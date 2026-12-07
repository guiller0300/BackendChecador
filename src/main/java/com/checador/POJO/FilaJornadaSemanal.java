package com.checador.POJO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Renglón de reportes/jornada_semanal.jrxml: una semana de una persona, ya con formato h:mm. Los totales de la persona
 * vienen repetidos en cada renglón (la plantilla los imprime al cierre del grupo) para no hacer cuentas en el jrxml.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FilaJornadaSemanal {
	private Integer personaId;
	private String numero;
	private String nombre;
	private String puesto;
	private String departamento;

	private String semana;
	private String jornada;
	private String tope;
	private String programado;
	private String trabajado;
	private String autorizado;
	private String maxDiario;
	private String porTope;
	private String pagable;
	private String dobles;
	private String triples;
	private String sinAutorizar;
	private String diasExtra;
	private String alertas;
	/** 1 si la semana pasa los máximos de ley o tiene avisos del art. 66 (para resaltarla). */
	@Builder.Default private Integer conAlerta = 0;

	private String totales;
}
