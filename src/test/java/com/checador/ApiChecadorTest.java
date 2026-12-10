package com.checador;

import static org.assertj.core.api.Assertions.assertThat;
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

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcBuilderCustomizer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.checador.seguridad.Rol;
import com.checador.seguridad.SesionesUsuario;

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
	@Autowired SesionesUsuario sesiones;

	private static final String AUTH = "Authorization";
	/** Sesión de administrador que llevan todas las peticiones que no traen su propio Authorization. */
	private static String tokenAdmin;

	@TestConfiguration
	static class ConSesion {
		@Bean
		MockMvcBuilderCustomizer sesionPorDefecto() {
			return b -> b.defaultRequest(get("/").with(r -> {
				if (r.getHeader(AUTH) == null && tokenAdmin != null) r.addHeader(AUTH, "Bearer " + tokenAdmin);
				return r;
			}));
		}
	}

	@BeforeEach
	void sesionAdministrador() {
		if (tokenAdmin == null) tokenAdmin = sesiones.abrir(new SesionesUsuario.Usuario(5, "admin", "Administrador de prueba", Rol.ADMINISTRADOR, false));
	}

	/** Encabezado Authorization de una sesión de otra persona (para revisar creado_por / modificado_por). */
	private String como(int personalId) {
		return "Bearer " + sesiones.abrir(new SesionesUsuario.Usuario(personalId, "p" + personalId, "Persona " + personalId, Rol.ADMINISTRADOR, false));
	}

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

		// Conceptos: se agrega uno nuevo (id automático) y los que no vienen (3 a 12) no se borran: quedan inactivos (V10)
		mvc.perform(put(BASE + "/conceptos-permiso").contentType(MediaType.APPLICATION_JSON)
				.content(json("[{'id':1,'clave':'IMSS','nombre':'IMSS o médico','pagado':true,'horasMes':2,'excedenteId':2},"
						+ "{'id':2,'clave':'IMSS-NP','nombre':'IMSS sin goce','pagado':false},"
						+ "{'id':null,'clave':'SIN','nombre':'Sindicato','pagado':true,'cuentaTrabajado':true,'tipoSugerido':'SALIDA_REGRESO'}]")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(13)))
				.andExpect(jsonPath("$[0].horasMes", is(2.0)))
				.andExpect(jsonPath("$[12].id", is(13))).andExpect(jsonPath("$[12].activo", is(true)))
				.andExpect(jsonPath("$[11].id", is(12))).andExpect(jsonPath("$[11].activo", is(false)));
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

		// Cancelar: sin motivo no; el intercambio devuelto se cancela junto con su devolución; nunca se borra
		mvc.perform(put(BASE + "/cambios-turno/1/cancelar").contentType(MediaType.APPLICATION_JSON).content(json("{'motivo':''}")))
				.andExpect(status().isBadRequest());
		mvc.perform(put(BASE + "/cambios-turno/1/cancelar").contentType(MediaType.APPLICATION_JSON).content(json("{'motivo':'Ya no fue'}")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.cancelado", is(true))).andExpect(jsonPath("$.cancelado_motivo", is("Ya no fue")));
		mvc.perform(put(BASE + "/cambios-turno/1/cancelar").contentType(MediaType.APPLICATION_JSON).content(json("{'motivo':'Otra vez'}")))
				.andExpect(status().isBadRequest());
		// La devolución ya quedó cancelada con el intercambio: no se cancela dos veces
		mvc.perform(put(BASE + "/cambios-turno/2/cancelar").contentType(MediaType.APPLICATION_JSON).content(json("{'motivo':'Se equivocó de día'}")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", is("Ese cambio ya está cancelado.")));

		mvc.perform(get(BASE + "/catalogos"))
				.andExpect(jsonPath("$.cambios_turno", hasSize(3)))
				.andExpect(jsonPath("$.cambios_turno[0].tipo", is("INTERCAMBIO")))
				.andExpect(jsonPath("$.cambios_turno[0].cancelado", is(true)))
				.andExpect(jsonPath("$.cambios_turno[?(@.id == 2)].cancelado", org.hamcrest.Matchers.contains(true)))
				.andExpect(jsonPath("$.cambios_turno[?(@.id == 2)].cancelado_motivo",
						org.hamcrest.Matchers.contains("Se canceló el intercambio que pagaba: Ya no fue")))
				// El cambio de descanso no tiene que ver con el intercambio: sigue vigente
				.andExpect(jsonPath("$.cambios_turno[?(@.id == 3)].cancelado", org.hamcrest.Matchers.contains(false)));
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
		// La pantalla de firma (sin sesión) ve al responsable del aviso de privacidad, pero no el RFC ni el registro patronal
		mvc.perform(get(BASE + "/trabajador/aviso-privacidad").header(AUTH, "")).andExpect(status().isOk())
				.andExpect(jsonPath("$.razon_social", is("Servicio Gasolinero Ejemplo, S.A. de C.V.")))
				.andExpect(jsonPath("$.domicilio", is("Av. Principal 100, Col. Centro, C.P. 54000")))
				.andExpect(jsonPath("$.rfc", nullValue())).andExpect(jsonPath("$.registro_patronal", nullValue()));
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

	@Test
	@Order(13)
	void reporteDescansosYFestivos() throws Exception {
		// El front decide qué día es domingo, descanso o festivo trabajado (motor JS → diasDescansosFestivos)
		String cuerpo = json("{'desde':'2026-11-30','hasta':'2026-12-06','personal_ids':[1,2],'dias':["
				+ "{'personal_id':1,'fecha':'2026-12-01','programado':'Festivo: Día de prueba','entrada':'21:52','salida':'06:04 (+1)',"
				+ "'trabajado_min':458,'festivo':'Día de prueba','festivo_trabajado':true,'conceptos':'Salario doble por festivo trabajado (art. 75)'},"
				+ "{'personal_id':1,'fecha':'2026-12-06','programado':'Descanso','entrada':'06:00','salida':'14:00','trabajado_min':480,"
				+ "'domingo':true,'descanso_trabajado':true,'dias_seguidos':8,"
				+ "'conceptos':'Prima dominical 25% (art. 71); Salario doble por descanso trabajado (art. 73); 8 días seguidos sin descanso (art. 69)'},"
				+ "{'personal_id':2,'fecha':'2026-12-01','programado':'Festivo: Día de prueba','festivo':'Día de prueba',"
				+ "'conceptos':'Festivo descansado con goce de sueldo (art. 74)'},"
				+ "{'personal_id':1,'fecha':'2026-11-01','domingo':true,'trabajado_min':999}]}");
		byte[] pdf = mvc.perform(post(BASE + "/reportes/descansos-festivos?formato=pdf").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
				.andExpect(status().isOk())
				.andExpect(content().contentType("application/pdf"))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Content-Disposition",
						org.hamcrest.Matchers.containsString("descansos-festivos_2026-11-30_2026-12-06.pdf")))
				.andReturn().getResponse().getContentAsByteArray();
		guardar("descansos-festivos.pdf", pdf);
		String texto = textoPdf(pdf);
		org.assertj.core.api.Assertions.assertThat(texto)
				.contains("DESCANSOS, DOMINGOS Y FESTIVOS")
				.contains("Mar 01/12/2026")
				.contains("21:52 E·R") // checada del equipo de ese día
				.contains("Salario doble por festivo trabajado (art. 75)")
				.contains("Dom 06/12/2026")
				.contains("8 días seguidos sin")
				.contains("Domingos trabajados: 1")
				.contains("Descansos trabajados: 1 (8:00)")
				.contains("Festivos trabajados: 1 (7:38)")
				.contains("Festivos descansados: 1") // persona 2
				.contains("Días de más sin descanso: 1")
				.contains("Prima dominical: 25%")
				.doesNotContain("16:39"); // el día fuera del periodo no sale

		byte[] xlsx = mvc.perform(post(BASE + "/reportes/descansos-festivos?formato=xlsx").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
				.andExpect(status().isOk())
				.andExpect(content().contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
				.andReturn().getResponse().getContentAsByteArray();
		guardar("descansos-festivos.xlsx", xlsx);
		org.assertj.core.api.Assertions.assertThat(textoXlsx(xlsx)).contains("Prima dominical 25% (art. 71)").contains("21:52 E·R");

		// Sin días: cada persona sale con su leyenda
		byte[] vacio = mvc.perform(post(BASE + "/reportes/descansos-festivos").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'desde':'2026-11-30','hasta':'2026-12-06','personal_ids':[1]}")))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
		org.assertj.core.api.Assertions.assertThat(textoPdf(vacio)).contains("Sin domingos, descansos ni festivos trabajados");

		mvc.perform(post(BASE + "/reportes/descansos-festivos").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'desde':'2026-12-06','hasta':'2026-11-30','personal_ids':[1]}")))
				.andExpect(status().isBadRequest());
	}

	@Test
	@Order(14)
	void registroSinChecarComida() throws Exception {
		// Si la empresa no checa la comida, la columna dice lo que tomó el motor y la leyenda lo explica
		mvc.perform(put(BASE + "/reglas").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'reglas':{'toleranciaEntradaMin':10,'extraRequiereAutorizacion':true,'retardoEsFaltaMin':null,'diaInicioSemana':1,"
						+ "'criterioTopeSemanal':'PROPORCIONAL','registrarComida':false},"
						+ "'limites_ley':[{'anio':2026,'horas':48,'extraDobleSemana':9,'extraMaxDia':4,'extraMaxDias':4,'extraTripleMaxSemana':4,'jornadaMaxDia':12}]}")))
				.andExpect(status().isOk());
		byte[] pdf = mvc.perform(post(BASE + "/reportes/registro-jornada").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'desde':'2026-12-01','hasta':'2026-12-01','personal_ids':[1],'dias':[{'personal_id':1,'fecha':'2026-12-01',"
						+ "'programado':'21:30–05:30','entrada':'21:52','comida':'30 min (no se checa)','salida':'06:04 (+1)','trabajado_min':458,'estado':'RETARDO'}]}")))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
		guardar("registro-jornada-sin-comida.pdf", pdf);
		org.assertj.core.api.Assertions.assertThat(textoPdf(pdf)).contains("30 min (no se").contains("La comida no se checa");
		mvc.perform(get(BASE + "/catalogos")).andExpect(jsonPath("$.reglas.registrarComida", is(false)));
	}

	@Test
	@Order(15)
	void reporteFaltasYPermisos() throws Exception {
		// El front decide qué es falta y qué permiso (motor JS → diasFaltasPermisos)
		String cuerpo = json("{'desde':'2026-11-30','hasta':'2026-12-06','personal_ids':[1,2],'dias':["
				+ "{'personal_id':1,'fecha':'2026-12-03','programado':'06:00–14:00','tipo':'PERMISO','forma':'Parcial 10:00–11:30',"
				+ "'conceptos':'Cita IMSS','con_goce_min':60,'sin_goce_min':30,'trabajo_min':0,'incapacidad':false,'detalle':'Consulta familiar'},"
				+ "{'personal_id':1,'fecha':'2026-12-02','programado':'06:00–14:00','tipo':'PERMISO','forma':'Día completo',"
				+ "'conceptos':'Incapacidad IMSS','con_goce_min':0,'sin_goce_min':480,'trabajo_min':0,'incapacidad':true},"
				+ "{'personal_id':2,'fecha':'2026-12-04','programado':'06:00–14:00','tipo':'FALTA','conceptos':'Sin checada de entrada ni permiso',"
				+ "'faltas_30_dias':4,'detalle':'Falta'},"
				+ "{'personal_id':2,'fecha':'2026-12-03','programado':'06:00–14:00','tipo':'FALTA','conceptos':'Sin checada de entrada ni permiso'},"
				+ "{'personal_id':2,'fecha':'2026-11-20','tipo':'FALTA','conceptos':'Fuera del periodo'}]}");
		byte[] pdf = mvc.perform(post(BASE + "/reportes/faltas-permisos?formato=pdf").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
				.andExpect(status().isOk())
				.andExpect(content().contentType("application/pdf"))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Content-Disposition",
						org.hamcrest.Matchers.containsString("faltas-permisos_2026-11-30_2026-12-06.pdf")))
				.andReturn().getResponse().getContentAsByteArray();
		guardar("faltas-permisos.pdf", pdf);
		String texto = textoPdf(pdf);
		org.assertj.core.api.Assertions.assertThat(texto)
				.contains("FALTAS, PERMISOS E INCAPACIDADES")
				.contains("Incapacidad")
				.contains("Cita IMSS")
				.contains("1:00")
				.contains("0:30")
				.contains("8:00")
				.contains("4 faltas en 30 días (art. 47")
				.contains("Faltas: 0     Días de incapacidad: 1     Permisos: 1")
				.contains("Faltas: 2")
				.contains("Avisos art. 47: 1")
				.contains("Huella de las checadas")
				.doesNotContain("Fuera del periodo");
		// Orden por fecha: la incapacidad del 2 va antes que el permiso del 3
		org.assertj.core.api.Assertions.assertThat(texto.indexOf("Mié 02/12/2026")).isGreaterThan(-1).isLessThan(texto.indexOf("Jue 03/12/2026"));

		byte[] xlsx = mvc.perform(post(BASE + "/reportes/faltas-permisos?formato=xlsx").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
				.andExpect(status().isOk())
				.andExpect(content().contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
				.andReturn().getResponse().getContentAsByteArray();
		guardar("faltas-permisos.xlsx", xlsx);
		org.assertj.core.api.Assertions.assertThat(textoXlsx(xlsx)).contains("Consulta familiar").contains("Parcial 10:00–11:30");

		byte[] vacio = mvc.perform(post(BASE + "/reportes/faltas-permisos").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'desde':'2026-11-30','hasta':'2026-12-06','personal_ids':[1]}")))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
		org.assertj.core.api.Assertions.assertThat(textoPdf(vacio)).contains("Sin faltas ni permisos en el periodo.");

		mvc.perform(post(BASE + "/reportes/faltas-permisos").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'desde':'2026-11-30','hasta':'2026-12-06','personal_ids':[1],'dias':[{'personal_id':1,'fecha':'2026-12-01','tipo':'OTRO'}]}")))
				.andExpect(status().isBadRequest());
	}

	@Test
	@Order(16)
	void reporteIncidenciasNomina() throws Exception {
		// Los totales los calcula el front (motor JS → incidenciasNomina); el backend da formato, horas en decimal
		String cuerpo = json("{'desde':'2026-11-16','hasta':'2026-11-30','personal_ids':[1,2],'notas':'Tiempo extra de las semanas que cierran en el periodo: 16/11 al 22/11.',"
				+ "'personas':[{'personal_id':1,'dias_programados':10,'dias_trabajados':9,'faltas':1,'retardos':2,'faltas_por_retardos':0,"
				+ "'trabajado_min':4350,'debe_min':25,'dobles_min':240,'triples_min':90,'extra_sin_autorizar_min':30,'domingos':1,"
				+ "'descansos_trabajados':1,'descanso_min':484,'festivos_trabajados':0,'festivo_min':0,'festivos_descansados':1,'dias_incapacidad':1,"
				+ "'con_goce_min':60,'sin_goce_min':30,'trabajo_min':0,'permisos_concepto':'Incapacidad IMSS 8:00; IMSS o médico 1:00',"
				+ "'observaciones':'Semana 16/11: 5:00 h al triple'}]}");
		byte[] xlsx = mvc.perform(post(BASE + "/reportes/incidencias-nomina").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
				.andExpect(status().isOk())
				.andExpect(content().contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Content-Disposition",
						org.hamcrest.Matchers.containsString("incidencias-nomina_2026-11-16_2026-11-30.xlsx")))
				.andReturn().getResponse().getContentAsByteArray();
		guardar("incidencias-nomina.xlsx", xlsx);
		String texto = textoXlsx(xlsx);
		org.assertj.core.api.Assertions.assertThat(texto)
				.contains("INCIDENCIAS PARA NÓMINA")
				.contains("Persona Uno")
				.contains("Incapacidad IMSS 8:00; IMSS o médico 1:00")
				.contains("<v>72.5</v>") // 4350 min como número
				.contains("<v>1.5</v>") // triples
				.contains("Sin datos del periodo.") // persona 2 no vino en el cuerpo
				.contains("16/11 al 22/11")
				.contains("Horas en decimal");

		mvc.perform(post(BASE + "/reportes/incidencias-nomina?formato=pdf").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
				.andExpect(status().isBadRequest());
	}

	@Test
	@Order(17)
	void saldoYConstanciaDeVacaciones() throws Exception {
		// La constancia necesita domicilio, ciudad y quién firma (como el acuerdo)
		mvc.perform(put(BASE + "/empresa").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'razon_social':'Servicio Gasolinero Ejemplo','domicilio':'Av. Principal 100','ciudad':'Tlalnepantla de Baz',"
						+ "'representante':'Representante Legal','cargo_representante':'Gerente general'}")))
				.andExpect(status().isOk());
		// El catálogo quedó sin Vacaciones (orden 4): se vuelve a dar de alta; se reconoce por la clave VAC, no por el id
		String conceptos = mvc.perform(put(BASE + "/conceptos-permiso").contentType(MediaType.APPLICATION_JSON)
				.content(json("[{'id':1,'clave':'IMSS','nombre':'IMSS o médico','pagado':true,'horasMes':2,'excedenteId':2},"
						+ "{'id':2,'clave':'IMSS-NP','nombre':'IMSS sin goce','pagado':false},"
						+ "{'id':13,'clave':'SIN','nombre':'Sindicato','pagado':true,'cuentaTrabajado':true,'tipoSugerido':'SALIDA_REGRESO'},"
						+ "{'id':null,'clave':'VAC','nombre':'Vacaciones','pagado':true,'tipoSugerido':'DIA_COMPLETO'}]")))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		// El Vacaciones viejo (id 6) sigue en la lista, inactivo: se toma el nuevo
		List<Integer> vacs = com.jayway.jsonpath.JsonPath.read(conceptos, "$[?(@.clave == 'VAC' && @.activo == true)].id");
		int vac = vacs.get(0);
		// Persona 1 ingresó el 15/03/2024 (el orden 2 la guardó sin fecha): cumplió 2 años el 15/03/2026 (14 días, art. 76)
		mvc.perform(put(BASE + "/personal/1").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'id':1,'numero':'101','nombre':'Persona Uno','departamento':'Despacho','puesto':'Comodín','activo':true,"
						+ "'fecha_ingreso':'2024-03-15'}")))
				.andExpect(status().isOk());
		for (String f : List.of("2026-04-06", "2026-04-07", "2026-12-21")) {
			mvc.perform(post(BASE + "/permisos").contentType(MediaType.APPLICATION_JSON)
					.content(json("{'personal_id':1,'fecha':'" + f + "','tipo':'DIA_COMPLETO','partes':[{'concepto_id':" + vac + ",'minutos':480}]}")))
					.andExpect(status().isCreated());
		}
		mvc.perform(get(BASE + "/reportes/vacaciones?personal_ids=1&personal_ids=2&fecha=2026-12-07"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].antiguedad", is("2 años y 8 meses")))
				.andExpect(jsonPath("$[0].anios_cumplidos", is(2)))
				.andExpect(jsonPath("$[0].anios", hasSize(1))) // el 1er año (15/03/2025) ya pasó los 18 meses
				.andExpect(jsonPath("$[0].anios[0].numero", is(2)))
				.andExpect(jsonPath("$[0].anios[0].dias", is(14)))
				.andExpect(jsonPath("$[0].anios[0].disfrutados", is(2)))
				.andExpect(jsonPath("$[0].anios[0].limite", is("2026-09-14")))
				.andExpect(jsonPath("$[0].pendientes", is(12)))
				.andExpect(jsonPath("$[0].vencidos", is(12)))
				.andExpect(jsonPath("$[0].programadas[0]", is("2026-12-21")))
				.andExpect(jsonPath("$[0].dias_proximo", is(16)))
				.andExpect(jsonPath("$[1].aviso", org.hamcrest.Matchers.containsString("Sin fecha de ingreso")));

		byte[] pdf = mvc.perform(get(BASE + "/reportes/constancia-vacaciones?personal_ids=1&fecha=2026-12-07"))
				.andExpect(status().isOk())
				.andExpect(content().contentType("application/pdf"))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Content-Disposition",
						org.hamcrest.Matchers.containsString("constancia-vacaciones_101_2026-12-07.pdf")))
				.andReturn().getResponse().getContentAsByteArray();
		guardar("constancia-vacaciones.pdf", pdf);
		org.assertj.core.api.Assertions.assertThat(textoPdf(pdf))
				.contains("CONSTANCIA DE ANTIGÜEDAD Y VACACIONES")
				.contains("antigüedad de 2 años y 8 meses")
				.contains("cumplido el 15/03/2026")
				.contains("14 días de")
				.contains("prima vacacional de 25%")
				.contains("14/09/2026")
				.contains("Plazo vencido (art. 81)")
				.contains("Disfrutó: 06/04/26, 07/04/26")
				.contains("Programadas: 21/12/26")
				.contains("Representante Legal");

		// Sin fecha de ingreso no hay constancia
		mvc.perform(get(BASE + "/reportes/constancia-vacaciones?personal_ids=1&personal_ids=2&fecha=2026-12-07"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("Persona Dos")));
	}

	@Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

	/** PNG real de 40x20 en data URL y trazos con n puntos, como los manda signature_pad. */
	private static String pngFirma() throws Exception {
		java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(40, 20, java.awt.image.BufferedImage.TYPE_INT_ARGB);
		img.getGraphics().drawLine(2, 10, 38, 12);
		java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
		javax.imageio.ImageIO.write(img, "png", out);
		return "data:image/png;base64," + java.util.Base64.getEncoder().encodeToString(out.toByteArray());
	}

	private static String trazos(int n) {
		StringBuilder sb = new StringBuilder("[{\"penColor\":\"black\",\"points\":[");
		for (int i = 0; i < n; i++) sb.append(i == 0 ? "" : ",").append("{\"x\":").append(i * 3).append(",\"y\":10,\"time\":").append(1000 + i * 16).append(",\"pressure\":0.5}");
		return sb.append("]}]").toString();
	}

	private String firma(String decision, int minutos, String png, String trazos) throws Exception {
		return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(
				java.util.Map.of("decision", decision, "minutos", minutos, "firma_png", png, "trazos", trazos));
	}

	@Test
	@Order(18)
	void firmaDelTrabajadorEnPantalla() throws Exception {
		String futuro = java.time.LocalDate.now().plusDays(5).toString();
		String pasado = java.time.LocalDate.now().minusDays(5).toString();
		String png = pngFirma();
		var mapper = new com.fasterxml.jackson.databind.ObjectMapper();

		// RH asigna el NIP: reglas de NIP y nunca sale en la respuesta
		mvc.perform(put(BASE + "/personal/1/nip").contentType(MediaType.APPLICATION_JSON).content(json("{'nip':'1234'}")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("serie")));
		mvc.perform(put(BASE + "/personal/1/nip").contentType(MediaType.APPLICATION_JSON).content(json("{'nip':'101'}")))
				.andExpect(status().isBadRequest());
		mvc.perform(put(BASE + "/personal/1/nip").contentType(MediaType.APPLICATION_JSON).content(json("{'nip':'2580'}")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.cambiar", is(true))).andExpect(jsonPath("$.nip_hash").doesNotExist());
		mvc.perform(get(BASE + "/nips")).andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].personal_id", is(1)));

		// Sin NIP no entra; con NIP equivocado cuenta los intentos
		mvc.perform(post(BASE + "/trabajador/sesion").contentType(MediaType.APPLICATION_JSON).content(json("{'numero':'201','nip':'2580'}")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("no tienes NIP")));
		mvc.perform(post(BASE + "/trabajador/sesion").contentType(MediaType.APPLICATION_JSON).content(json("{'numero':'101','nip':'9999'}")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("Te quedan 4")));
		String r = mvc.perform(post(BASE + "/trabajador/sesion").contentType(MediaType.APPLICATION_JSON).content(json("{'numero':'101','nip':'2580'}")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.cambiar_nip", is(true))).andExpect(jsonPath("$.nombre", is("Persona Uno")))
				.andReturn().getResponse().getContentAsString();
		String token = mapper.readTree(r).get("token").asText();

		// Sin token no; con el NIP que le dio RH tampoco puede firmar: primero pone uno suyo
		mvc.perform(get(BASE + "/trabajador/extras")).andExpect(status().isUnauthorized());
		mvc.perform(get(BASE + "/trabajador/extras").header("X-Sesion-Trabajador", token)).andExpect(status().isBadRequest());
		mvc.perform(put(BASE + "/trabajador/nip").header("X-Sesion-Trabajador", token).contentType(MediaType.APPLICATION_JSON)
				.content(json("{'nip':'2580'}"))).andExpect(status().isBadRequest());
		mvc.perform(put(BASE + "/trabajador/nip").header("X-Sesion-Trabajador", token).contentType(MediaType.APPLICATION_JSON)
				.content(json("{'nip':'73915'}"))).andExpect(status().isOk()).andExpect(jsonPath("$.cambiar_nip", is(false)));

		// Dos autorizaciones: una por adelantado y una ya trabajada
		String a1 = mvc.perform(post(BASE + "/extras").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'personal_id':1,'fecha':'" + futuro + "','minutos':90,'motivo':'Inventario','autorizo':'Encargado'}")))
				.andReturn().getResponse().getContentAsString();
		int idFuturo = mapper.readTree(a1).get("id").asInt();
		String a2 = mvc.perform(post(BASE + "/extras").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'personal_id':1,'fecha':'" + pasado + "','minutos':45,'motivo':'Relevo'}")))
				.andReturn().getResponse().getContentAsString();
		int idPasado = mapper.readTree(a2).get("id").asInt();

		mvc.perform(get(BASE + "/trabajador/extras").header("X-Sesion-Trabajador", token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.id == " + idFuturo + ")].puede_rechazar", org.hamcrest.Matchers.contains(true)))
				.andExpect(jsonPath("$[?(@.id == " + idFuturo + ")].texto_acepto",
						org.hamcrest.Matchers.contains(org.hamcrest.Matchers.containsString("acepto de manera voluntaria laborar 1 hora 30 min"))))
				.andExpect(jsonPath("$[?(@.id == " + idPasado + ")].puede_rechazar", org.hamcrest.Matchers.contains(false)));

		String url = BASE + "/trabajador/extras/" + idFuturo + "/firma";
		// Firma vacía, PNG falso, minutos que ya no son los de la autorización: no
		mvc.perform(post(url).header("X-Sesion-Trabajador", token).contentType(MediaType.APPLICATION_JSON).content(firma("ACEPTO", 90, png, trazos(3))))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("vacía")));
		mvc.perform(post(url).header("X-Sesion-Trabajador", token).contentType(MediaType.APPLICATION_JSON)
				.content(firma("ACEPTO", 90, "data:image/png;base64,aG9sYQ==", trazos(20)))).andExpect(status().isBadRequest());
		mvc.perform(post(url).header("X-Sesion-Trabajador", token).contentType(MediaType.APPLICATION_JSON).content(firma("ACEPTO", 60, png, trazos(20))))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("cambió")));

		// Acepta firmando: queda la huella y la cadena empieza en ceros
		String f1 = mvc.perform(post(url).header("X-Sesion-Trabajador", token).contentType(MediaType.APPLICATION_JSON).content(firma("ACEPTO", 90, png, trazos(20))))
				.andExpect(status().isOk()).andExpect(jsonPath("$.decision", is("ACEPTO")))
				.andExpect(jsonPath("$.hash_anterior", is("0".repeat(64))))
				.andReturn().getResponse().getContentAsString();
		var firma1 = mapper.readTree(f1);
		org.assertj.core.api.Assertions.assertThat(firma1.get("hash").asText())
				.isEqualTo(com.checador.util.Nip.sha256(firma1.get("documento").asText()));
		org.assertj.core.api.Assertions.assertThat(firma1.get("documento").asText()).contains("\"texto\":\"Yo, Persona Uno, acepto");
		mvc.perform(get(BASE + "/extras?desde=" + futuro + "&hasta=" + futuro))
				.andExpect(jsonPath("$[0].aceptacion", is("ACEPTO"))).andExpect(jsonPath("$[0].aceptacion_medio", is("FIRMA_DIGITAL")))
				.andExpect(jsonPath("$[0].aceptacion_firma_id", is(firma1.get("id").asInt())));
		// No se firma dos veces ni se cambia a mano
		mvc.perform(post(url).header("X-Sesion-Trabajador", token).contentType(MediaType.APPLICATION_JSON).content(firma("RECHAZO", 90, png, trazos(20))))
				.andExpect(status().isBadRequest());
		mvc.perform(put(BASE + "/extras/" + idFuturo + "/aceptacion").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'aceptacion':'RECHAZO','aceptacion_medio':'OTRO'}")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("firmó en pantalla")));
		mvc.perform(get(BASE + "/firmas-extra/" + firma1.get("id").asInt() + "/imagen"))
				.andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_PNG));

		// Lo ya trabajado no se rechaza; se acepta y encadena con la anterior
		String url2 = BASE + "/trabajador/extras/" + idPasado + "/firma";
		mvc.perform(post(url2).header("X-Sesion-Trabajador", token).contentType(MediaType.APPLICATION_JSON).content(firma("RECHAZO", 45, png, trazos(20))))
				.andExpect(status().isBadRequest());
		mvc.perform(post(url2).header("X-Sesion-Trabajador", token).contentType(MediaType.APPLICATION_JSON).content(firma("ACEPTO", 45, png, trazos(20))))
				.andExpect(status().isOk()).andExpect(jsonPath("$.hash_anterior", is(firma1.get("hash").asText())));

		// Si le suben los minutos, vuelve a quedar pendiente y la firma vieja se conserva
		mvc.perform(post(BASE + "/extras").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'personal_id':1,'fecha':'" + futuro + "','minutos':120,'motivo':'Inventario'}")))
				.andExpect(jsonPath("$.aceptacion", nullValue())).andExpect(jsonPath("$.aceptacion_firma_id", nullValue()));
		mvc.perform(get(BASE + "/extras/" + idFuturo + "/firmas")).andExpect(jsonPath("$", hasSize(1)));

		mvc.perform(get(BASE + "/firmas-extra/verificar"))
				.andExpect(jsonPath("$.total", is(2))).andExpect(jsonPath("$.correctas", is(2))).andExpect(jsonPath("$.errores", hasSize(0)));
		// Si alguien cambia la decisión en la base, la verificación lo detecta
		jdbc.update("UPDATE checador_firmas_extra SET documento = REPLACE(documento, '\"minutos\":90', '\"minutos\":30') WHERE id = ?", firma1.get("id").asInt());
		mvc.perform(get(BASE + "/firmas-extra/verificar"))
				.andExpect(jsonPath("$.correctas", is(1)))
				.andExpect(jsonPath("$.errores[0]", org.hamcrest.Matchers.containsString("no coincide con su hash")));

		// Cerrar sesión invalida el token; RH reinicia el NIP y bloquea por intentos
		mvc.perform(delete(BASE + "/trabajador/sesion").header("X-Sesion-Trabajador", token)).andExpect(status().isNoContent());
		mvc.perform(get(BASE + "/trabajador/extras").header("X-Sesion-Trabajador", token)).andExpect(status().isUnauthorized());
		for (int i = 0; i < 4; i++) {
			mvc.perform(post(BASE + "/trabajador/sesion").contentType(MediaType.APPLICATION_JSON).content(json("{'numero':'101','nip':'1111'}")))
					.andExpect(status().isBadRequest());
		}
		mvc.perform(post(BASE + "/trabajador/sesion").contentType(MediaType.APPLICATION_JSON).content(json("{'numero':'101','nip':'1111'}")))
				.andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("Se bloqueó")));
		mvc.perform(post(BASE + "/trabajador/sesion").contentType(MediaType.APPLICATION_JSON).content(json("{'numero':'101','nip':'73915'}")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("bloqueado")));
		mvc.perform(put(BASE + "/personal/1/nip").contentType(MediaType.APPLICATION_JSON).content(json("{'nip':'4826'}"))).andExpect(status().isOk());
		mvc.perform(post(BASE + "/trabajador/sesion").contentType(MediaType.APPLICATION_JSON).content(json("{'numero':'101','nip':'4826'}")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.cambiar_nip", is(true)));
	}

	/** Una columna de una fila, sin depender de mayúsculas en el nombre (H2 las regresa en mayúsculas). */
	private Object columna(String sql, String col, Object... params) {
		return jdbc.queryForMap(sql, params).get(col);
	}

	@Test
	@Order(19)
	void auditoriaYBorradoLogico() throws Exception {
		// Permiso: creado_por al alta, modificado_por al editar, activo = 0 al borrar (la fila sigue en la base)
		String permiso = mvc.perform(post(BASE + "/permisos").header(AUTH, como(7)).contentType(MediaType.APPLICATION_JSON)
				.content(json("{'personal_id':1,'fecha':'2027-03-02','tipo':'DIA_COMPLETO','minutos':480,'partes':[{'concepto_id':1,'minutos':480}]}")))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		int idPermiso = com.jayway.jsonpath.JsonPath.read(permiso, "$.id");
		String filaPermiso = "SELECT * FROM checador_permisos WHERE id = ?";
		assertThat(columna(filaPermiso, "creado_por", idPermiso)).isEqualTo(7);
		assertThat(columna(filaPermiso, "modificado", idPermiso)).isNull();
		assertThat(columna(filaPermiso, "activo", idPermiso)).isEqualTo(true);
		mvc.perform(put(BASE + "/permisos/" + idPermiso).header(AUTH, como(8)).contentType(MediaType.APPLICATION_JSON)
				.content(json("{'personal_id':1,'fecha':'2027-03-02','tipo':'DIA_COMPLETO','minutos':480,'partes':[{'concepto_id':2,'minutos':480}]}")))
				.andExpect(status().isOk());
		assertThat(columna(filaPermiso, "modificado_por", idPermiso)).isEqualTo(8);
		assertThat(columna(filaPermiso, "modificado", idPermiso)).isNotNull();
		// La parte con el concepto anterior queda inactiva, no se borra
		assertThat(jdbc.queryForList("SELECT activo FROM checador_permisos_partes WHERE permiso_id = ? ORDER BY concepto_id", Boolean.class, idPermiso))
				.containsExactly(false, true);
		mvc.perform(delete(BASE + "/permisos/" + idPermiso).header(AUTH, como(9))).andExpect(status().isNoContent());
		assertThat(columna(filaPermiso, "activo", idPermiso)).isEqualTo(false);
		assertThat(columna(filaPermiso, "modificado_por", idPermiso)).isEqualTo(9);
		mvc.perform(get(BASE + "/permisos?desde=2027-03-01&hasta=2027-03-07")).andExpect(jsonPath("$", hasSize(0)));
		mvc.perform(delete(BASE + "/permisos/" + idPermiso)).andExpect(status().isNotFound());

		// Extra: al borrarlo y volver a capturar el mismo día se reactiva la misma fila (la llave única sigue siendo persona + día)
		String extra = mvc.perform(post(BASE + "/extras").header(AUTH, como(7)).contentType(MediaType.APPLICATION_JSON)
				.content(json("{'personal_id':1,'fecha':'2027-03-03','minutos':90,'motivo':'Inventario'}")))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		int idExtra = com.jayway.jsonpath.JsonPath.read(extra, "$.id");
		mvc.perform(delete(BASE + "/extras/" + idExtra).header(AUTH, como(9))).andExpect(status().isNoContent());
		mvc.perform(get(BASE + "/extras?desde=2027-03-01&hasta=2027-03-07")).andExpect(jsonPath("$", hasSize(0)));
		mvc.perform(post(BASE + "/extras").header(AUTH, como(8)).contentType(MediaType.APPLICATION_JSON)
				.content(json("{'personal_id':1,'fecha':'2027-03-03','minutos':45,'motivo':'Otra vez'}")))
				.andExpect(jsonPath("$.id", is(idExtra))).andExpect(jsonPath("$.minutos", is(45))).andExpect(jsonPath("$.aceptacion", nullValue()));
		String filaExtra = "SELECT * FROM checador_autorizaciones_extra WHERE id = ?";
		assertThat(columna(filaExtra, "activo", idExtra)).isEqualTo(true);
		assertThat(columna(filaExtra, "creado_por", idExtra)).isEqualTo(7);
		assertThat(columna(filaExtra, "modificado_por", idExtra)).isEqualTo(8);
		mvc.perform(get(BASE + "/extras?desde=2027-03-01&hasta=2027-03-07")).andExpect(jsonPath("$", hasSize(1)));

		// Festivo: quitarlo lo desactiva y volver a ponerlo reactiva la misma fecha
		String festivos = mvc.perform(get(BASE + "/festivos")).andReturn().getResponse().getContentAsString();
		String conNuevo = festivos.substring(0, festivos.length() - 1) + (festivos.length() > 2 ? "," : "") + "{\"fecha\":\"2027-05-05\",\"nombre\":\"Prueba\"}]";
		String filaFestivo = "SELECT * FROM checador_festivos WHERE fecha = '2027-05-05'";
		mvc.perform(put(BASE + "/festivos").header(AUTH, como(7)).contentType(MediaType.APPLICATION_JSON).content(conNuevo)).andExpect(status().isOk());
		mvc.perform(put(BASE + "/festivos").header(AUTH, como(9)).contentType(MediaType.APPLICATION_JSON).content(festivos)).andExpect(status().isOk());
		assertThat(columna(filaFestivo, "activo")).isEqualTo(false);
		assertThat(columna(filaFestivo, "modificado_por")).isEqualTo(9);
		mvc.perform(put(BASE + "/festivos").header(AUTH, como(8)).contentType(MediaType.APPLICATION_JSON).content(conNuevo))
				.andExpect(status().isOk()).andExpect(jsonPath("$[?(@.fecha == '2027-05-05')]", hasSize(1)));
		assertThat(columna(filaFestivo, "activo")).isEqualTo(true);
		assertThat(columna(filaFestivo, "creado_por")).isEqualTo(7);
		mvc.perform(put(BASE + "/festivos").contentType(MediaType.APPLICATION_JSON).content(festivos)).andExpect(status().isOk());

		// Guardar los mismos turnos otra vez no marca como modificadas las filas que no cambiaron
		String turnos = json("[{'clave':'M','nombre':'Matutino','entrada':'05:30','salida':'13:30','comidaMin':30,'color':'#e8a200'},"
				+ "{'clave':'V','nombre':'Vespertino','entrada':'13:30','salida':'21:30','comidaMin':30,'color':'#8a3f8f'},"
				+ "{'clave':'N','nombre':'Nocturno','entrada':'21:30','salida':'05:30','comidaMin':30,'color':'#26407f'}]");
		mvc.perform(put(BASE + "/turnos").contentType(MediaType.APPLICATION_JSON).content(turnos)).andExpect(status().isOk());
		List<java.util.Map<String, Object>> antes = jdbc.queryForList("SELECT clave, modificado, modificado_por FROM checador_turnos ORDER BY clave");
		mvc.perform(put(BASE + "/turnos").header(AUTH, como(9)).contentType(MediaType.APPLICATION_JSON).content(turnos)).andExpect(status().isOk());
		assertThat(jdbc.queryForList("SELECT clave, modificado, modificado_por FROM checador_turnos ORDER BY clave")).isEqualTo(antes);

		// Sin sesión válida no se guarda nada
		mvc.perform(post(BASE + "/extras").header(AUTH, "Bearer inventado").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'personal_id':1,'fecha':'2027-03-04','minutos':30,'motivo':'Sin usuario'}")))
				.andExpect(status().isUnauthorized());
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM checador_autorizaciones_extra WHERE fecha = '2027-03-04'", Integer.class)).isZero();
	}

	/** Entra con número y contraseña (sin la sesión de prueba) y regresa el encabezado Authorization. */
	private String entrar(String numero, String contrasena) throws Exception {
		String r = mvc.perform(post(BASE + "/sesion").header(AUTH, "").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'numero':'" + numero + "','contrasena':'" + contrasena + "'}")))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return "Bearer " + com.jayway.jsonpath.JsonPath.read(r, "$.token");
	}

	private String cambiarContrasena(String auth, String actual, String nueva) throws Exception {
		String r = mvc.perform(put(BASE + "/sesion/contrasena").header(AUTH, auth).contentType(MediaType.APPLICATION_JSON)
				.content(json("{'actual':'" + actual + "','nueva':'" + nueva + "'}")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.cambiar", is(false))).andReturn().getResponse().getContentAsString();
		return "Bearer " + com.jayway.jsonpath.JsonPath.read(r, "$.token");
	}

	@Test
	@Order(20)
	void loginYRoles() throws Exception {
		// Sin sesión, la API no responde nada; la pantalla del trabajador (NIP) sigue sin pedir login
		mvc.perform(get(BASE + "/catalogos").header(AUTH, "")).andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("Vuelve a entrar")));
		mvc.perform(get(BASE + "/catalogos").header(AUTH, "Bearer inventado")).andExpect(status().isUnauthorized());
		mvc.perform(post(BASE + "/trabajador/sesion").header(AUTH, "").contentType(MediaType.APPLICATION_JSON).content(json("{'numero':'202','nip':'1357'}")))
				.andExpect(status().isBadRequest());

		// Instalación nueva: el primer administrador se crea desde la pantalla de entrada, y solo una vez
		mvc.perform(get(BASE + "/sesion/estado").header(AUTH, "")).andExpect(jsonPath("$.primer_uso", is(true)));
		mvc.perform(post(BASE + "/sesion/primer-administrador").header(AUTH, "").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'numero':'101','contrasena':'corta'}")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", is("La contraseña debe tener al menos 8 caracteres.")));
		String r = mvc.perform(post(BASE + "/sesion/primer-administrador").header(AUTH, "").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'numero':'101','contrasena':'Gasolina-2027'}")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.rol", is("ADMINISTRADOR"))).andExpect(jsonPath("$.nombre", is("Persona Uno")))
				.andExpect(jsonPath("$.cambiar", is(false))).andReturn().getResponse().getContentAsString();
		String admin = "Bearer " + com.jayway.jsonpath.JsonPath.read(r, "$.token");
		mvc.perform(get(BASE + "/sesion/estado").header(AUTH, "")).andExpect(jsonPath("$.primer_uso", is(false)));
		mvc.perform(post(BASE + "/sesion/primer-administrador").header(AUTH, "").contentType(MediaType.APPLICATION_JSON)
				.content(json("{'numero':'999','nombre':'Intruso','contrasena':'Gasolina-2027'}")))
				.andExpect(status().isBadRequest());
		mvc.perform(get(BASE + "/sesion").header(AUTH, admin)).andExpect(jsonPath("$.numero", is("101"))).andExpect(jsonPath("$.rol", is("ADMINISTRADOR")));

		// El administrador da acceso desde Empleados: la contraseña que pone es temporal
		mvc.perform(put(BASE + "/personal/2/usuario").header(AUTH, admin).contentType(MediaType.APPLICATION_JSON)
				.content(json("{'rol':'ENCARGADO','contrasena':'Temporal-201'}")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.rol", is("ENCARGADO"))).andExpect(jsonPath("$.cambiar", is(true)));
		mvc.perform(put(BASE + "/personal/3/usuario").header(AUTH, admin).contentType(MediaType.APPLICATION_JSON)
				.content(json("{'rol':'CONSULTA','contrasena':'Temporal-202'}"))).andExpect(status().isOk());
		mvc.perform(put(BASE + "/personal/3/usuario").header(AUTH, admin).contentType(MediaType.APPLICATION_JSON).content(json("{'rol':'JEFE'}")))
				.andExpect(status().isBadRequest());
		mvc.perform(get(BASE + "/usuarios").header(AUTH, admin)).andExpect(jsonPath("$", hasSize(3)))
				.andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("pbkdf2"))));
		assertThat(jdbc.queryForObject("SELECT creado_por FROM checador_usuarios WHERE personal_id = 2", Integer.class)).isEqualTo(1);

		// Encargado: primero cambia la contraseña; luego opera, pero no configura
		String temporal = entrar("201", "Temporal-201");
		mvc.perform(get(BASE + "/catalogos").header(AUTH, temporal)).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.message", is("Primero cambia la contraseña que te dieron.")));
		mvc.perform(put(BASE + "/sesion/contrasena").header(AUTH, temporal).contentType(MediaType.APPLICATION_JSON)
				.content(json("{'actual':'Temporal-201','nueva':'201'}"))).andExpect(status().isBadRequest());
		String encargado = cambiarContrasena(temporal, "Temporal-201", "Despacho-Noche-1");
		mvc.perform(get(BASE + "/catalogos").header(AUTH, temporal)).andExpect(status().isUnauthorized());
		mvc.perform(get(BASE + "/catalogos").header(AUTH, encargado)).andExpect(status().isOk());
		mvc.perform(delete(BASE + "/extras/99999").header(AUTH, encargado)).andExpect(status().isNotFound());
		mvc.perform(put(BASE + "/reglas").header(AUTH, encargado).contentType(MediaType.APPLICATION_JSON).content(json("{'reglas':{}}")))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.message", is("Solo un administrador puede hacer esto.")));
		mvc.perform(get(BASE + "/usuarios").header(AUTH, encargado)).andExpect(status().isForbidden());
		mvc.perform(get(BASE + "/nips").header(AUTH, encargado)).andExpect(status().isForbidden());

		// Consulta: ve, pero no guarda
		String consulta = cambiarContrasena(entrar("202", "Temporal-202"), "Temporal-202", "Solo-Mirar-202");
		mvc.perform(get(BASE + "/catalogos").header(AUTH, consulta)).andExpect(status().isOk());
		mvc.perform(delete(BASE + "/extras/99999").header(AUTH, consulta)).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("consulta")));

		// 5 intentos fallidos bloquean 15 minutos
		for (int i = 0; i < 4; i++) {
			mvc.perform(post(BASE + "/sesion").header(AUTH, "").contentType(MediaType.APPLICATION_JSON).content(json("{'numero':'202','contrasena':'otra-cosa'}")))
					.andExpect(status().isBadRequest());
		}
		mvc.perform(post(BASE + "/sesion").header(AUTH, "").contentType(MediaType.APPLICATION_JSON).content(json("{'numero':'202','contrasena':'otra-cosa'}")))
				.andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("Se bloqueó")));
		mvc.perform(post(BASE + "/sesion").header(AUTH, "").contentType(MediaType.APPLICATION_JSON).content(json("{'numero':'202','contrasena':'Solo-Mirar-202'}")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("bloqueado")));
		mvc.perform(post(BASE + "/sesion").header(AUTH, "").contentType(MediaType.APPLICATION_JSON).content(json("{'numero':'no-existe','contrasena':'Gasolina-2027'}")))
				.andExpect(jsonPath("$.message", is("Número o contraseña incorrectos.")));

		// Siempre queda al menos un administrador
		mvc.perform(delete(BASE + "/personal/1/usuario").header(AUTH, admin))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("único administrador")));
		mvc.perform(put(BASE + "/personal/1/usuario").header(AUTH, admin).contentType(MediaType.APPLICATION_JSON).content(json("{'rol':'ENCARGADO'}")))
				.andExpect(status().isBadRequest());

		// Quitar el acceso cierra sus sesiones y ya no puede entrar
		mvc.perform(delete(BASE + "/personal/2/usuario").header(AUTH, admin)).andExpect(status().isNoContent());
		mvc.perform(get(BASE + "/catalogos").header(AUTH, encargado)).andExpect(status().isUnauthorized());
		mvc.perform(post(BASE + "/sesion").header(AUTH, "").contentType(MediaType.APPLICATION_JSON).content(json("{'numero':'201','contrasena':'Despacho-Noche-1'}")))
				.andExpect(status().isBadRequest());

		// Salir
		mvc.perform(delete(BASE + "/sesion").header(AUTH, admin)).andExpect(status().isNoContent());
		mvc.perform(get(BASE + "/catalogos").header(AUTH, admin)).andExpect(status().isUnauthorized());
		assertThat(entrar("101", "Gasolina-2027")).startsWith("Bearer ");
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
