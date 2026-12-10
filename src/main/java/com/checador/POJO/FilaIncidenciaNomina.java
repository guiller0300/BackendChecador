package com.checador.POJO;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Renglón de reportes/incidencias_nomina.jrxml: los totales del periodo de una persona. Las horas van en decimal
 * (1.50 = 1 h 30 min) para que Excel las tome como número.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FilaIncidenciaNomina {
	private String numero;
	private String nombre;
	private String puesto;
	private String departamento;

	private Integer diasProgramados;
	private Integer diasTrabajados;
	private Integer faltas;
	private Integer retardos;
	private Integer faltasPorRetardos;
	private BigDecimal horasTrabajadas;
	private BigDecimal horasDebe;
	private BigDecimal extraDobles;
	private BigDecimal extraTriples;
	private BigDecimal extraSinAutorizar;
	private Integer domingos;
	private Integer descansosTrabajados;
	private BigDecimal horasDescanso;
	private Integer festivosTrabajados;
	private BigDecimal horasFestivo;
	private Integer festivosDescansados;
	private Integer diasIncapacidad;
	private BigDecimal permisoConGoce;
	private BigDecimal permisoSinGoce;
	private BigDecimal permisoTrabajo;
	private String permisosConcepto;
	private String observaciones;
}
