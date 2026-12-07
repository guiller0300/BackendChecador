package com.checador.POJO;

import java.math.BigDecimal;
import java.time.LocalDate;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Persona que checa. numero = ID de usuario (PIN) en el checador.
 * puesto: Despachador, Comodín, Administrativo... (los despachadores y comodines cubren las 24 h).
 * salario_diario: opcional; la plantilla 24 h lo usa para comparar contratar contra pagar tiempo extra.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Personal {
	private Integer id;
	private String numero;
	private String nombre;
	private String departamento;
	private Boolean activo;
	private String puesto;
	private LocalDate fecha_ingreso;
	private BigDecimal salario_diario;

	public Personal(Integer id, String numero, String nombre, String departamento, Boolean activo) {
		this(id, numero, nombre, departamento, activo, null, null, null);
	}
}
