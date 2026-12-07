package com.checador.POJO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Datos del patrón que salen en los reportes (tabla checador_empresa, una sola fila). */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Empresa {
	private String razon_social;
	private String rfc;
	private String registro_patronal;
	private String domicilio;
	private String ciudad;
	private String representante;
	private String cargo_representante;
}
