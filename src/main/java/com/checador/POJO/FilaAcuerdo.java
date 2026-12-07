package com.checador.POJO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Una persona en la plantilla reportes/acuerdo_registro.jrxml (una hoja por persona). */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FilaAcuerdo {
	private Integer personaId;
	private String numero;
	private String nombre;
	private String puesto;
	private String departamento;
	private String ingreso;
}
