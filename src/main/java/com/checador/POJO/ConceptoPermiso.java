package com.checador.POJO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Concepto de permiso con sus topes (null = sin tope). excedenteId: a dónde va lo que rebase un tope. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ConceptoPermiso {
	private Integer id;
	private String clave;
	private String nombre;
	private Boolean pagado;
	private Boolean cuentaTrabajado;
	private Double maxHoras;
	private Double horasMes;
	private Double horasAnio;
	private Integer vecesMes;
	private Integer vecesAnio;
	private Integer excedenteId;
	private String tipoSugerido;
	private Boolean requiereComprobante;
	private Boolean activo;
}
