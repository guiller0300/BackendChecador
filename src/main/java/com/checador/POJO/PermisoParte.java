package com.checador.POJO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Minutos de un permiso cargados a un concepto (el excedente de un tope va a otro concepto). */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PermisoParte {
	private Integer concepto_id;
	private Integer minutos;
}
