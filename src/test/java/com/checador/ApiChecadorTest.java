package com.checador;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Recorre la API como la usa el front (ChecadorStore.js) y el push ADMS del checador. Corre sobre una base H2
 * en memoria (perfil "prueba", src/test/resources) para no tocar el MySQL de desarrollo.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("prueba")
@TestPropertySource(properties = { "checador.adms.auto-registrar=false", "checador.adms.diagnostico=true",
		"checador.adms.diagnostico-archivo=" + ApiChecadorTest.DIAGNOSTICO })
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ApiChecadorTest {

	private static final String BASE = "/rh/checador";
	static final String DIAGNOSTICO = "target/adms-diagnostico-prueba.log";

	@Autowired MockMvc mvc;

	private String json(String s) {
		return s.replace('\'', '"');
	}

	@Test
	@Order(1)
	void catalogosIniciales() throws Exception {
		mvc.perform(get(BASE + "/catalogos"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.turnos", hasSize(3)))
				.andExpect(jsonPath("$.turnos[2].clave", is("N")))
				.andExpect(jsonPath("$.turnos[2].entrada", is("21:30")))
				.andExpect(jsonPath("$.turnos[2].comidaMin", is(30)))
				.andExpect(jsonPath("$.limites_ley", hasSize(5)))
				.andExpect(jsonPath("$.limites_ley[4].horas", is(40)))
				.andExpect(jsonPath("$.limites_ley[4].extraDobleSemana", is(12)))
				.andExpect(jsonPath("$.conceptos_permiso[0].horasMes", is(1.5)))
				.andExpect(jsonPath("$.conceptos_permiso[0].excedenteId", is(2)))
				.andExpect(jsonPath("$.festivos[0].fecha", is("2026-01-01")))
				.andExpect(jsonPath("$.relojes[0].protocolo", is("ADMS")))
				.andExpect(jsonPath("$.personal", hasSize(0)));
	}

	@Test
	@Order(2)
	void altaDePersonalHorarioYAsignacion() throws Exception {
		mvc.perform(post(BASE + "/personal").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'numero':'101','nombre':'Persona Uno','departamento':'Despacho','puesto':'Despachador',"
						+ "'fecha_ingreso':'2024-03-15','salario_diario':315.04}")))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.id", is(1))).andExpect(jsonPath("$.activo", is(true)))
				.andExpect(jsonPath("$.puesto", is("Despachador"))).andExpect(jsonPath("$.fecha_ingreso", is("2024-03-15")))
				.andExpect(jsonPath("$.salario_diario", is(315.04)));
		// El número es el ID en el checador: no se puede repetir
		mvc.perform(post(BASE + "/personal").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'numero':'101','nombre':'Otra persona'}")))
				.andExpect(status().isBadRequest());
		mvc.perform(post(BASE + "/personal").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'numero':'999','nombre':'Otra persona','salario_diario':-1}")))
				.andExpect(status().isBadRequest());
		// Editar conserva el número propio
		mvc.perform(put(BASE + "/personal/1").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'id':1,'numero':'101','nombre':'Persona Uno','departamento':'Despacho','puesto':'Comodín','activo':true}")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.puesto", is("Comodín")));

		// Rol nocturno, descansa domingo (como lo arma horarioDeRol del front)
		String nocturno = "{'entrada':'21:30','salida':'05:30','comidaMin':30}";
		mvc.perform(post(BASE + "/horarios").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'id':null,'clave':'R-NNNNNND','nombre':'Nocturno, descansa domingo','comidaCuentaJornada':true,'activo':true,'origen':'ROL',"
						+ "'dias':{'0':null,'1':" + nocturno + ",'2':" + nocturno + ",'3':" + nocturno + ",'4':" + nocturno + ",'5':" + nocturno + ",'6':" + nocturno + "}}")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id", is(1)))
				.andExpect(jsonPath("$.dias.0", nullValue()))
				.andExpect(jsonPath("$.dias.1.salida", is("05:30")));

		mvc.perform(post(BASE + "/horarios").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'clave':'OF','nombre':'Oficina','comidaCuentaJornada':false,'dias':{'1':{'entrada':'09:00','salida':'17:00','comidaMin':60}}}")))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.origen", is("MANUAL")));

		mvc.perform(post(BASE + "/asignaciones").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'personal_id':1,'horario_id':1,'desde':'2026-01-01'}")))
				.andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));

		// Cambio programado: la vigencia anterior se cierra un día antes
		mvc.perform(post(BASE + "/asignaciones").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'personal_id':1,'horario_id':2,'desde':'2026-12-07'}")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].hasta", is("2026-12-06")))
				.andExpect(jsonPath("$[1].desde", is("2026-12-07")))
				.andExpect(jsonPath("$[1].hasta", nullValue()));

		// Reasignar desde una fecha anterior reemplaza el cambio programado
		mvc.perform(post(BASE + "/asignaciones").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'personal_id':1,'horario_id':1,'desde':'2026-12-01'}")))
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].hasta", is("2026-11-30")))
				.andExpect(jsonPath("$[1].horario_id", is(1)));
	}

	@Test
	@Order(3)
	void pushAdmsYChecadas() throws Exception {
		java.nio.file.Files.deleteIfExists(java.nio.file.Path.of(DIAGNOSTICO));

		// Equipo desconocido: se rechaza (conserva sus checadas y las reenvía después)
		mvc.perform(get("/iclock/cdata?SN=ABC123&options=all")).andExpect(status().isForbidden());

		mvc.perform(put(BASE + "/relojes/1").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'nombre':'Checador de personal','serie':'ABC123','ip':'','puerto':4370,'protocolo':'ADMS','uso':'ACCESO','activo':true}")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.serie", is("ABC123"))).andExpect(jsonPath("$.ip", nullValue()));

		mvc.perform(get("/iclock/cdata?SN=ABC123&options=all&pushver=2.4.1"))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("GET OPTION FROM: ABC123")));

		String attlog = "101\t2026-12-01 21:52:10\t0\t15\t0\t0\n"
				+ "101\t2026-12-02 02:01:00\t2\t15\t0\t0\n"
				+ "101\t2026-12-02 02:31:30\t3\t25\t0\t0\n"
				+ "101\t2026-12-02 06:04:59\t1\t15\t0\t0\n"
				+ "999\t2026-12-02 06:05:00\t1\t15\t0\t0\n" // no registrado: se guarda pero no sale en /checadas
				+ "basura\n";
		mvc.perform(post("/iclock/cdata?SN=ABC123&table=ATTLOG&Stamp=9999").contentType(MediaType.TEXT_PLAIN).content(attlog))
				.andExpect(status().isOk()).andExpect(content().string("OK: 5\n"));
		// Reenvío: no duplica
		mvc.perform(post("/iclock/cdata?SN=ABC123&table=ATTLOG").contentType(MediaType.APPLICATION_FORM_URLENCODED).content(attlog))
				.andExpect(status().isOk());
		mvc.perform(get("/iclock/getrequest?SN=ABC123")).andExpect(content().string("OK\n"));

		mvc.perform(get(BASE + "/checadas?desde=2026-12-01&hasta=2026-12-02"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(4)))
				.andExpect(jsonPath("$[0].personal_id", is(1)))
				.andExpect(jsonPath("$[0].fecha", is("2026-12-01")))
				.andExpect(jsonPath("$[0].hora", is("21:52")))
				.andExpect(jsonPath("$[0].estado", is(0)))
				.andExpect(jsonPath("$[0].verificacion", is("ROSTRO")))
				.andExpect(jsonPath("$[2].verificacion", is("PALMA")))
				.andExpect(jsonPath("$[3].fecha", is("2026-12-02")));

		// El reloj guardó la IP desde la que se conectó
		mvc.perform(get(BASE + "/relojes")).andExpect(jsonPath("$[0].ip", is("127.0.0.1")));

		// Rutas de firmwares más nuevos: se contesta OK para que el equipo no se quede reintentando
		mvc.perform(post("/iclock/registry?SN=ABC123").content("DeviceType=acc")).andExpect(status().isOk()).andExpect(content().string("OK\n"));

		// Diagnóstico: quedó todo lo que mandó el equipo y lo que se le contestó (los tabuladores se ven como ⇥)
		String diag = java.nio.file.Files.readString(java.nio.file.Path.of(DIAGNOSTICO));
		org.assertj.core.api.Assertions.assertThat(diag)
				.contains("POST /iclock/cdata?SN=ABC123&table=ATTLOG&Stamp=9999  -> 200")
				.contains("  > 101⇥2026-12-01 21:52:10⇥0⇥15⇥0⇥0")
				.contains("  < OK: 5")
				.contains("GET /iclock/cdata?SN=ABC123&options=all  -> 403")
				.contains("POST /iclock/registry?SN=ABC123  -> 200");
	}

	@Test
	@Order(4)
	void permisosConPartes() throws Exception {
		mvc.perform(post(BASE + "/permisos").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'id':null,'personal_id':1,'fecha':'2026-12-02','tipo':'SALIDA_REGRESO','hora':'09:30','hasta':'11:00','minutos':90,"
						+ "'partes':[{'concepto_id':1,'minutos':30},{'concepto_id':2,'minutos':60}],'motivo':'Laboratorio'}")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id", is(1)))
				.andExpect(jsonPath("$.hora", is("09:30")))
				.andExpect(jsonPath("$.partes", hasSize(2)));

		mvc.perform(put(BASE + "/permisos/1").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'personal_id':1,'fecha':'2026-12-02','tipo':'DIA_COMPLETO','hora':'09:30','minutos':480,'partes':[{'concepto_id':6,'minutos':480}]}")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.hora", nullValue()))
				.andExpect(jsonPath("$.partes[0].concepto_id", is(6)));

		mvc.perform(post(BASE + "/permisos").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'personal_id':1,'fecha':'2026-12-03','tipo':'ENTRADA_TARDE'}")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message", is("Falta la hora del permiso.")));

		mvc.perform(get(BASE + "/permisos?desde=2026-12-01&hasta=2026-12-08")).andExpect(jsonPath("$", hasSize(1)));
		mvc.perform(delete(BASE + "/permisos/1")).andExpect(status().isNoContent());
		mvc.perform(get(BASE + "/permisos?desde=2026-12-01&hasta=2026-12-08")).andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	@Order(5)
	void tiempoExtraUnoPorDia() throws Exception {
		mvc.perform(post(BASE + "/extras").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'id':null,'personal_id':1,'fecha':'2026-12-01','minutos':120,'motivo':'Cubrió al vespertino'}")))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.id", is(1)));
		// Otra vez el mismo día sin id: actualiza la misma autorización
		mvc.perform(post(BASE + "/extras").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'id':null,'personal_id':1,'fecha':'2026-12-01','minutos':60,'motivo':'Corte de caja'}")))
				.andExpect(jsonPath("$.id", is(1))).andExpect(jsonPath("$.minutos", is(60)));
		mvc.perform(get(BASE + "/extras?desde=2026-12-01&hasta=2026-12-07")).andExpect(jsonPath("$", hasSize(1)));
		mvc.perform(delete(BASE + "/extras/1")).andExpect(status().isNoContent());
		mvc.perform(delete(BASE + "/extras/1")).andExpect(status().isNotFound());
		mvc.perform(get("/no-existe")).andExpect(status().isNotFound());
		mvc.perform(delete(BASE + "/catalogos")).andExpect(status().isMethodNotAllowed());
	}

	@Test
	@Order(6)
	void reglasTurnosYConceptos() throws Exception {
		mvc.perform(put(BASE + "/reglas").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'reglas':{'toleranciaEntradaMin':10,'extraRequiereAutorizacion':true,'retardoEsFaltaMin':null,'diaInicioSemana':1,'criterioTopeSemanal':'PROPORCIONAL'},"
						+ "'limites_ley':[{'anio':2026,'horas':48,'extraDobleSemana':9,'extraMaxDia':4,'extraMaxDias':4,'extraTripleMaxSemana':4,'jornadaMaxDia':12}]}")))
				.andExpect(status().isOk());
		mvc.perform(get(BASE + "/catalogos"))
				.andExpect(jsonPath("$.reglas.toleranciaEntradaMin", is(10)))
				.andExpect(jsonPath("$.reglas.extraRequiereAutorizacion", is(true)))
				.andExpect(jsonPath("$.reglas.retardoEsFaltaMin", nullValue()))
				.andExpect(jsonPath("$.reglas.criterioTopeSemanal", is("PROPORCIONAL")))
				.andExpect(jsonPath("$.limites_ley", hasSize(1)));
		mvc.perform(put(BASE + "/reglas").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'reglas':{'criterioTopeSemanal':'NOCTURNO'}}")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message", is("criterioTopeSemanal debe ser UNIFORME o PROPORCIONAL.")));

		mvc.perform(put(BASE + "/turnos").contentType(MediaType.APPLICATION_JSON)
				.content(json("[{'clave':'M','nombre':'Matutino','entrada':'05:30','salida':'13:30','comidaMin':30,'color':'#e8a200'},"
						+ "{'clave':'V','nombre':'Vespertino','entrada':'13:30','salida':'21:30','comidaMin':30,'color':'#8a3f8f'},"
						+ "{'clave':'N','nombre':'Nocturno','entrada':'21:30','salida':'05:30','comidaMin':30,'color':'#26407f'}]")))
				.andExpect(status().isOk()).andExpect(jsonPath("$[1].salida", is("21:30")));

		// Conceptos: se agrega uno nuevo (id automático) y se quita el 12 (sin uso → se borra)
		mvc.perform(put(BASE + "/conceptos-permiso").contentType(MediaType.APPLICATION_JSON)
				.content(json("[{'id':1,'clave':'IMSS','nombre':'IMSS o médico','pagado':true,'horasMes':2,'excedenteId':2},"
						+ "{'id':2,'clave':'IMSS-NP','nombre':'IMSS sin goce','pagado':false},"
						+ "{'id':null,'clave':'SIN','nombre':'Sindicato','pagado':true,'cuentaTrabajado':true,'tipoSugerido':'SALIDA_REGRESO'}]")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(3)))
				.andExpect(jsonPath("$[0].horasMes", is(2.0)))
				.andExpect(jsonPath("$[2].id", is(13)));
	}

	@Test
	@Order(7)
	void cambiosDeTurnoConTrazabilidad() throws Exception {
		mvc.perform(post(BASE + "/personal").contentType(MediaType.APPLICATION_JSON).content(json("{'numero':'201','nombre':'Persona Dos'}")))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.id", is(2)));
		mvc.perform(post(BASE + "/personal").contentType(MediaType.APPLICATION_JSON).content(json("{'numero':'202','nombre':'Persona Tres'}")))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.id", is(3)));

		String turno = "'entrada':'21:30','salida':'05:30','comida_min':30";
		// Intercambio: la 2 cubre el nocturno de la 1; la 1 le debe el día
		mvc.perform(post(BASE + "/cambios-turno").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'fecha':'2026-12-08','tipo':'INTERCAMBIO','personal_id':1,'cubre_id':2," + turno
						+ ",'motivo':'Cita familiar','solicito':'Persona Uno','autorizo':'Encargado','goce':true}")))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.id", is(1))).andExpect(jsonPath("$.entrada", is("21:30")))
				.andExpect(jsonPath("$.cancelado", is(false))).andExpect(jsonPath("$.goce", nullValue()));

		// Sin quién autorizó, a sí mismo, el mismo turno dos veces, o quien cubre con doble turno: no
		mvc.perform(post(BASE + "/cambios-turno").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'fecha':'2026-12-09','tipo':'COBERTURA','personal_id':1,'cubre_id':3," + turno + "}")))
				.andExpect(status().isBadRequest());
		mvc.perform(post(BASE + "/cambios-turno").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'fecha':'2026-12-09','tipo':'COBERTURA','personal_id':1,'cubre_id':1," + turno + ",'autorizo':'Encargado'}")))
				.andExpect(status().isBadRequest());
		mvc.perform(post(BASE + "/cambios-turno").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'fecha':'2026-12-08','tipo':'COBERTURA','personal_id':1,'cubre_id':3," + turno + ",'autorizo':'Encargado'}")))
				.andExpect(status().isBadRequest());
		mvc.perform(post(BASE + "/cambios-turno").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'fecha':'2026-12-08','tipo':'COBERTURA','personal_id':3,'cubre_id':2," + turno + ",'autorizo':'Encargado'}")))
				.andExpect(status().isBadRequest());

		// Una devolución al revés no pasa; la correcta sí, y solo una vez
		mvc.perform(post(BASE + "/cambios-turno").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'fecha':'2026-12-15','tipo':'DEVOLUCION','devuelve_id':1,'personal_id':1,'cubre_id':2," + turno + ",'autorizo':'Encargado'}")))
				.andExpect(status().isBadRequest());
		mvc.perform(post(BASE + "/cambios-turno").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'fecha':'2026-12-15','tipo':'DEVOLUCION','devuelve_id':1,'personal_id':2,'cubre_id':1," + turno + ",'autorizo':'Encargado'}")))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.id", is(2))).andExpect(jsonPath("$.devuelve_id", is(1)));
		mvc.perform(post(BASE + "/cambios-turno").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'fecha':'2026-12-16','tipo':'DEVOLUCION','devuelve_id':1,'personal_id':2,'cubre_id':1," + turno + ",'autorizo':'Encargado'}")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", is("Ese intercambio ya está devuelto.")));

		// Mover el descanso dentro de la semana
		mvc.perform(post(BASE + "/cambios-turno").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'fecha':'2026-12-13','tipo':'MOVER_DESCANSO','personal_id':1,'fecha_descanso':'2026-12-10'," + turno + ",'autorizo':'Encargado'}")))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.cubre_id", nullValue())).andExpect(jsonPath("$.fecha_descanso", is("2026-12-10")));
		mvc.perform(post(BASE + "/cambios-turno").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'fecha':'2026-12-13','tipo':'MOVER_DESCANSO','personal_id':2,'fecha_descanso':'2026-12-23'," + turno + ",'autorizo':'Encargado'}")))
				.andExpect(status().isBadRequest());

		// Cancelar: el intercambio devuelto no, primero la devolución; nunca se borra
		mvc.perform(put(BASE + "/cambios-turno/1/cancelar").contentType(MediaType.APPLICATION_JSON).content(json("{'motivo':'Ya no fue'}")))
				.andExpect(status().isBadRequest());
		mvc.perform(put(BASE + "/cambios-turno/2/cancelar").contentType(MediaType.APPLICATION_JSON).content(json("{'motivo':'Se equivocó de día'}")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.cancelado", is(true)));
		mvc.perform(put(BASE + "/cambios-turno/1/cancelar").contentType(MediaType.APPLICATION_JSON).content(json("{'motivo':''}")))
				.andExpect(status().isBadRequest());
		mvc.perform(put(BASE + "/cambios-turno/1/cancelar").contentType(MediaType.APPLICATION_JSON).content(json("{'motivo':'Ya no fue'}")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.cancelado_motivo", is("Ya no fue")));
		mvc.perform(put(BASE + "/cambios-turno/1/cancelar").contentType(MediaType.APPLICATION_JSON).content(json("{'motivo':'Otra vez'}")))
				.andExpect(status().isBadRequest());

		mvc.perform(get(BASE + "/catalogos"))
				.andExpect(jsonPath("$.cambios_turno", hasSize(3)))
				.andExpect(jsonPath("$.cambios_turno[0].tipo", is("INTERCAMBIO")))
				.andExpect(jsonPath("$.cambios_turno[0].cancelado", is(true)));
	}

	@Test
	@Order(8)
	void aceptacionDelTiempoExtra() throws Exception {
		String futuro = java.time.LocalDate.now().plusDays(3).toString();
		String pasado = java.time.LocalDate.now().minusDays(3).toString();
		mvc.perform(post(BASE + "/extras").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'personal_id':1,'fecha':'" + futuro + "','minutos':60,'motivo':'Inventario','autorizo':'Encargado'}")))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.id", is(2)))
				.andExpect(jsonPath("$.autorizo", is("Encargado"))).andExpect(jsonPath("$.aceptacion", nullValue()));
		// Sin medio no; aceptó firmando la constancia
		mvc.perform(put(BASE + "/extras/2/aceptacion").contentType(MediaType.APPLICATION_JSON).content(json("{'aceptacion':'ACEPTO'}")))
				.andExpect(status().isBadRequest());
		mvc.perform(put(BASE + "/extras/2/aceptacion").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'aceptacion':'ACEPTO','aceptacion_medio':'FIRMA'}")))
				.andExpect(jsonPath("$.aceptacion", is("ACEPTO"))).andExpect(jsonPath("$.aceptacion_medio", is("FIRMA")));
		// Si se le autoriza más de lo que aceptó, vuelve a quedar pendiente; si es lo mismo o menos, se conserva
		mvc.perform(post(BASE + "/extras").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'personal_id':1,'fecha':'" + futuro + "','minutos':60,'motivo':'Inventario'}")))
				.andExpect(jsonPath("$.aceptacion", is("ACEPTO")));
		mvc.perform(post(BASE + "/extras").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'personal_id':1,'fecha':'" + futuro + "','minutos':120,'motivo':'Inventario'}")))
				.andExpect(jsonPath("$.aceptacion", nullValue())).andExpect(jsonPath("$.aceptacion_medio", nullValue()));
		// Puede no aceptar lo que todavía no trabaja...
		mvc.perform(put(BASE + "/extras/2/aceptacion").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'aceptacion':'RECHAZO','aceptacion_medio':'DIGITAL','aceptacion_nota':'Tiene escuela'}")))
				.andExpect(jsonPath("$.aceptacion", is("RECHAZO")));
		// ...pero lo ya trabajado no se puede rechazar (se paga)
		mvc.perform(post(BASE + "/extras").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'personal_id':1,'fecha':'" + pasado + "','minutos':30,'motivo':'Relevo'}")))
				.andExpect(jsonPath("$.id", is(3)));
		mvc.perform(put(BASE + "/extras/3/aceptacion").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'aceptacion':'RECHAZO','aceptacion_medio':'OTRO'}")))
				.andExpect(status().isBadRequest());
		// Volver a pendiente
		mvc.perform(put(BASE + "/extras/2/aceptacion").contentType(MediaType.APPLICATION_JSON).content(json("{'aceptacion':null}")))
				.andExpect(jsonPath("$.aceptacion", nullValue()));
	}

	/** Los reportes generados se guardan aquí para revisarlos a ojo después de mvn test. */
	static final java.nio.file.Path REPORTES = java.nio.file.Path.of("target", "reportes-prueba");

	private static String textoPdf(byte[] pdf) throws Exception {
		com.lowagie.text.pdf.PdfReader lector = new com.lowagie.text.pdf.PdfReader(pdf);
		com.lowagie.text.pdf.parser.PdfTextExtractor extractor = new com.lowagie.text.pdf.parser.PdfTextExtractor(lector);
		StringBuilder sb = new StringBuilder();
		for (int i = 1; i <= lector.getNumberOfPages(); i++) sb.append(extractor.getTextFromPage(i)).append('\n');
		return sb.toString();
	}

	private static void guardar(String nombre, byte[] bytes) throws Exception {
		java.nio.file.Files.createDirectories(REPORTES);
		java.nio.file.Files.write(REPORTES.resolve(nombre), bytes);
	}

	@Test
	@Order(9)
	void datosDeLaEmpresa() throws Exception {
		mvc.perform(get(BASE + "/catalogos")).andExpect(jsonPath("$.empresa.razon_social", nullValue()));
		// Sin razón social no hay reporte: el registro tiene que decir de qué patrón es
		mvc.perform(post(BASE + "/reportes/registro-jornada").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'desde':'2026-12-01','hasta':'2026-12-07','personal_ids':[1]}")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("razón social")));
		mvc.perform(put(BASE + "/empresa").contentType(MediaType.APPLICATION_JSON).content(json("{'razon_social':'Servicio X','rfc':'NO-ES-RFC'}")))
				.andExpect(status().isBadRequest());
		mvc.perform(put(BASE + "/empresa").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'razon_social':'Servicio Gasolinero Ejemplo, S.A. de C.V.','rfc':'sge010203ab1','registro_patronal':'Y1234567890',"
						+ "'domicilio':'Av. Principal 100, Col. Centro, C.P. 54000','ciudad':'Tlalnepantla de Baz, Estado de México',"
						+ "'representante':'Representante Legal','cargo_representante':'Gerente general'}")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.rfc", is("SGE010203AB1")));
		mvc.perform(get(BASE + "/catalogos")).andExpect(jsonPath("$.empresa.ciudad", is("Tlalnepantla de Baz, Estado de México")));
	}

	@Test
	@Order(10)
	void reporteRegistroDeJornada() throws Exception {
		// El front manda su lectura del día (motor JS); las checadas las pone el backend tal como llegaron del equipo
		String cuerpo = json("{'desde':'2026-12-01','hasta':'2026-12-03','personal_ids':[1],'dias':["
				+ "{'personal_id':1,'fecha':'2026-12-01','programado':'21:30–05:30','entrada':'21:52','comida':'02:01–02:31',"
				+ "'salida':'06:04 (+1)','trabajado_min':458,'estado':'RETARDO','incidencias':'Retardo de 22 min'},"
				+ "{'personal_id':1,'fecha':'2026-12-02','programado':'Descanso','estado':'DESCANSO'},"
				+ "{'personal_id':1,'fecha':'2026-12-03','programado':'21:30–05:30','estado':'FALTA'},"
				+ "{'personal_id':99,'fecha':'2026-12-03','estado':'FALTA'}]}");
		byte[] pdf = mvc.perform(post(BASE + "/reportes/registro-jornada?formato=pdf").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
				.andExpect(status().isOk())
				.andExpect(content().contentType("application/pdf"))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Content-Disposition",
						org.hamcrest.Matchers.containsString("registro-jornada_2026-12-01_2026-12-03.pdf")))
				.andReturn().getResponse().getContentAsByteArray();
		guardar("registro-jornada.pdf", pdf);
		String texto = textoPdf(pdf);
		org.assertj.core.api.Assertions.assertThat(texto)
				.contains("Servicio Gasolinero Ejemplo")
				.contains("REGISTRO ELECTRÓNICO DE LA JORNADA")
				.contains("Persona Uno")
				.contains("21:52 E·R") // checada del 1o: entrada con rostro
				.contains("02:31 RD·P") // del 2: regreso de descanso con palma
				.contains("06:04 S·R")
				.contains("Retardo de 22 min")
				.contains("Días trabajados: 1")
				.contains("Horas trabajadas: 7:38")
				.contains("Faltas: 1")
				.contains("Firma de la persona trabajadora")
				.contains("Huella de las checadas");

		byte[] xlsx = mvc.perform(post(BASE + "/reportes/registro-jornada?formato=xlsx").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
				.andExpect(status().isOk())
				.andExpect(content().contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
				.andReturn().getResponse().getContentAsByteArray();
		guardar("registro-jornada.xlsx", xlsx);
		String hojas = textoXlsx(xlsx);
		org.assertj.core.api.Assertions.assertThat(hojas).contains("Persona Uno").contains("21:52 E·R").doesNotContain("Firma de la persona trabajadora");

		// Sin la lectura del front, salen solo los días con checadas
		byte[] soloChecadas = mvc.perform(post(BASE + "/reportes/registro-jornada").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'desde':'2026-12-01','hasta':'2026-12-31','personal_ids':[1]}")))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
		org.assertj.core.api.Assertions.assertThat(textoPdf(soloChecadas)).contains("Mar 01/12/2026").contains("Mié 02/12/2026");

		// Validaciones
		mvc.perform(post(BASE + "/reportes/registro-jornada").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'desde':'2026-12-01','hasta':'2026-12-07','personal_ids':[]}")))
				.andExpect(status().isBadRequest());
		mvc.perform(post(BASE + "/reportes/registro-jornada").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'desde':'2026-01-01','hasta':'2026-12-31','personal_ids':[1]}")))
				.andExpect(status().isBadRequest());
		mvc.perform(post(BASE + "/reportes/registro-jornada?formato=doc").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'desde':'2026-12-01','hasta':'2026-12-07','personal_ids':[1]}")))
				.andExpect(status().isBadRequest());
		mvc.perform(post(BASE + "/reportes/registro-jornada").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'desde':'2026-12-01','hasta':'2026-12-07','personal_ids':[777]}")))
				.andExpect(status().isBadRequest());
	}

	@Test
	@Order(11)
	void acuerdoDelRegistro() throws Exception {
		byte[] pdf = mvc.perform(get(BASE + "/reportes/acuerdo-registro?personal_ids=1,2&fecha=2026-12-07"))
				.andExpect(status().isOk()).andExpect(content().contentType("application/pdf"))
				.andReturn().getResponse().getContentAsByteArray();
		guardar("acuerdo-registro.pdf", pdf);
		String texto = textoPdf(pdf);
		org.assertj.core.api.Assertions.assertThat(texto)
				.contains("ACUERDO PARA EL REGISTRO ELECTRÓNICO")
				.contains("Tlalnepantla de Baz, Estado de México, a 7 de diciembre de 2026")
				.contains("Persona Uno")
				.contains("artículos 63 y 64") // la comida se checa (regla registrarComida)
				.contains("OCTAVA")
				.contains("POR EL PATRÓN");
		org.assertj.core.api.Assertions.assertThat(new com.lowagie.text.pdf.PdfReader(pdf).getNumberOfPages()).isEqualTo(2);

		// Sin domicilio, ciudad o representante no se imprime
		mvc.perform(put(BASE + "/empresa").contentType(MediaType.APPLICATION_JSON).content(json("{'razon_social':'Servicio Gasolinero Ejemplo'}")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.ciudad", nullValue()));
		mvc.perform(get(BASE + "/reportes/acuerdo-registro?personal_ids=1")).andExpect(status().isBadRequest());
	}

	@Test
	@Order(12)
	void reporteJornadaSemanal() throws Exception {
		// El front manda las semanas ya calculadas (motor JS → semanasJornadaExtra); el backend solo da formato.
		String cuerpo = json("{'desde':'2026-11-23','hasta':'2026-12-06','personal_ids':[2,1],'notas':'Topes. 2026: jornada 48 h a la semana.','semanas':["
				+ "{'personal_id':1,'inicio':'2026-11-23','fin':'2026-11-29','numero':48,'en_curso':false,'tipo_jornada':'Nocturna',"
				+ "'tope_min':2520,'programado_min':2400,'trabajado_min':2790,'extra_autorizado_min':60,'extra_max_diario_min':90,"
				+ "'extra_tope_min':120,'extra_pagable_min':270,'dobles_min':270,'triples_min':0,'extra_no_autorizado_min':35,"
				+ "'dias_con_extra':5,'alertas':'Extra en 5 días (máximo 3)'},"
				+ "{'personal_id':1,'inicio':'2026-11-30','fin':'2026-12-06','numero':49,'en_curso':true,'tipo_jornada':'Nocturna',"
				+ "'tope_min':2520,'programado_min':2400,'trabajado_min':1200,'extra_pagable_min':0,'dias_con_extra':0},"
				+ "{'personal_id':99,'inicio':'2026-11-30','fin':'2026-12-06','trabajado_min':10},"
				+ "{'personal_id':1,'inicio':'2026-10-05','fin':'2026-10-11','trabajado_min':999}]}");
		byte[] pdf = mvc.perform(post(BASE + "/reportes/jornada-semanal?formato=pdf").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
				.andExpect(status().isOk())
				.andExpect(content().contentType("application/pdf"))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Content-Disposition",
						org.hamcrest.Matchers.containsString("jornada-semanal_2026-11-23_2026-12-06.pdf")))
				.andReturn().getResponse().getContentAsByteArray();
		guardar("jornada-semanal.pdf", pdf);
		String texto = textoPdf(pdf);
		org.assertj.core.api.Assertions.assertThat(texto)
				.contains("JORNADA SEMANAL Y TIEMPO EXTRA")
				.contains("Semanas del 23/11/2026 al 06/12/2026")
				.contains("Persona Uno")
				.contains("48 · 23/11–29/11/26")
				.contains("49 · 30/11–06/12/26 *")
				.contains("46:30") // trabajado semana 48
				.contains("4:30") // extra pagable
				.contains("Extra en 5 días (máximo 3)")
				.contains("Trabajado: 66:30")
				.contains("Semanas con alerta: 1")
				.contains("Sin semanas en el periodo") // persona 2 no trae semanas
				.contains("Semana en curso")
				.contains("Topes. 2026")
				.doesNotContain("16:39"); // la semana de octubre queda fuera del periodo
		// Persona 1 (número menor) va antes que la 2 aunque se pidieron al revés
		org.assertj.core.api.Assertions.assertThat(texto.indexOf("Persona Uno")).isLessThan(texto.indexOf("Sin semanas en el periodo"));

		byte[] xlsx = mvc.perform(post(BASE + "/reportes/jornada-semanal?formato=xlsx").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
				.andExpect(status().isOk())
				.andExpect(content().contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
				.andReturn().getResponse().getContentAsByteArray();
		guardar("jornada-semanal.xlsx", xlsx);
		org.assertj.core.api.Assertions.assertThat(textoXlsx(xlsx)).contains("Persona Uno").contains("Extra en 5 días (máximo 3)");

		// Validaciones: semana que no es de 7 días, periodo de más de 93 días
		mvc.perform(post(BASE + "/reportes/jornada-semanal").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'desde':'2026-11-23','hasta':'2026-11-29','personal_ids':[1],'semanas':[{'personal_id':1,'inicio':'2026-11-23','fin':'2026-11-30'}]}")))
				.andExpect(status().isBadRequest());
		mvc.perform(post(BASE + "/reportes/jornada-semanal").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'desde':'2026-01-01','hasta':'2026-12-31','personal_ids':[1]}")))
				.andExpect(status().isBadRequest());
	}

	/** Texto de las celdas de un .xlsx (sharedStrings + hojas), para revisar el contenido sin POI. */
	private static String textoXlsx(byte[] xlsx) throws Exception {
		StringBuilder sb = new StringBuilder();
		try (java.util.zip.ZipInputStream zip = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(xlsx))) {
			for (java.util.zip.ZipEntry e; (e = zip.getNextEntry()) != null;) {
				if (e.getName().startsWith("xl/")) sb.append(new String(zip.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
			}
		}
		return sb.toString();
	}
}
