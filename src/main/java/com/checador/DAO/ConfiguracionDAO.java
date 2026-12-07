package com.checador.DAO;

import java.util.List;
import java.util.Map;

import com.checador.POJO.ConceptoPermiso;
import com.checador.POJO.Empresa;
import com.checador.POJO.Festivo;
import com.checador.POJO.LimiteLey;

/** Catálogos pequeños de configuración: reglas, límites de ley, festivos y conceptos de permiso. */
public interface ConfiguracionDAO {
	/** clave → valor en JSON (texto tal cual se guardó). */
	Map<String, String> reglas();
	void reemplazarReglas(Map<String, String> reglasJson);

	List<LimiteLey> limitesLey();
	void reemplazarLimitesLey(List<LimiteLey> limites);

	List<Festivo> festivos();
	void reemplazarFestivos(List<Festivo> festivos);

	/** Datos del patrón para los reportes (una sola fila). */
	Empresa empresa();
	void guardarEmpresa(Empresa e);

	List<ConceptoPermiso> conceptosPermiso();
	void insertarConcepto(ConceptoPermiso c);
	void actualizarConcepto(ConceptoPermiso c);
	void eliminarConcepto(int id);
}
