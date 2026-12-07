package com.checador.service;

import java.util.List;
import java.util.Map;

import com.checador.POJO.Asignacion;
import com.checador.POJO.ConceptoPermiso;
import com.checador.POJO.Empresa;
import com.checador.POJO.Festivo;
import com.checador.POJO.Horario;
import com.checador.POJO.NuevaAsignacion;
import com.checador.POJO.ReglasRequest;
import com.checador.POJO.Reloj;
import com.checador.POJO.Turno;

/** Turnos, horarios, checadores, asignaciones, reglas, conceptos de permiso y festivos. */
public interface ConfiguracionService {

	List<Turno> guardarTurnos(List<Turno> turnos);

	List<Horario> horarios();
	Horario guardarHorario(Horario h);

	List<Reloj> relojes();
	Reloj guardarReloj(Reloj r);

	/** Cambia el horario de una persona a partir de una fecha (cierra la vigencia anterior); regresa todas las asignaciones. */
	List<Asignacion> asignar(NuevaAsignacion a);

	/** Reglas con su tipo (número, booleano, texto o null). */
	Map<String, Object> reglas();
	ReglasRequest guardarReglas(ReglasRequest r);

	List<ConceptoPermiso> guardarConceptos(List<ConceptoPermiso> conceptos);

	List<Festivo> festivos();
	List<Festivo> guardarFestivos(List<Festivo> festivos);

	/** Datos del patrón para los reportes. */
	Empresa empresa();
	Empresa guardarEmpresa(Empresa e);
}
