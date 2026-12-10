package com.checador.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.checador.DAO.ExtrasDAO;
import com.checador.DAO.FirmasDAO;
import com.checador.DAO.PersonalDAO;
import com.checador.POJO.AutorizacionExtra;
import com.checador.POJO.EstadoNip;
import com.checador.POJO.FirmaExtra;
import com.checador.POJO.Personal;
import com.checador.util.NoEncontradoException;
import com.checador.util.Nip;
import com.checador.util.Validar;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class LogicaFirma implements FirmaService {

	@Autowired FirmasDAO firmasDAO;
	@Autowired ExtrasDAO extrasDAO;
	@Autowired PersonalDAO personalDAO;
	@Autowired SesionesTrabajador sesiones;
	@Autowired PlatformTransactionManager transacciones;

	/** Intentos fallidos seguidos antes de bloquear el NIP, y por cuánto tiempo. */
	static final int MAX_INTENTOS = 5;
	static final int MINUTOS_BLOQUEO = 15;
	/** Hash anterior de la primera firma de la cadena. */
	static final String HASH_INICIAL = "0".repeat(64);
	/** Días hacia atrás y adelante en que la persona ve sus autorizaciones pendientes. */
	private static final int DIAS_PENDIENTES = 31;
	private static final int MAX_PNG = 300 * 1024;
	private static final int MAX_TRAZOS = 1024 * 1024;
	private static final int MIN_PUNTOS = 10;
	private static final Set<String> DECISIONES = Set.of("ACEPTO", "RECHAZO");
	private static final DateTimeFormatter FECHA_LARGA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-MX"));
	private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

	private final ObjectMapper json = new ObjectMapper();
	/** La cadena de hashes necesita que las firmas se escriban una por una. */
	private final ReentrantLock candado = new ReentrantLock();

	// ==================== NIP (RH) ====================

	@Override
	public List<EstadoNip> estadosNip() {
		return firmasDAO.estadosNip();
	}

	@Override
	@Transactional
	public EstadoNip asignarNip(int personalId, String nip) {
		Personal p = persona(personalId);
		Nip.validar(nip, p.getNumero());
		firmasDAO.guardarNip(personalId, Nip.hashear(nip), true);
		sesiones.cerrarDe(personalId);
		return firmasDAO.estadoNip(personalId).orElseThrow();
	}

	@Override
	@Transactional
	public void quitarNip(int personalId) {
		persona(personalId);
		firmasDAO.quitarNip(personalId);
		sesiones.cerrarDe(personalId);
	}

	// ==================== Pantalla del trabajador ====================

	// Sin @Transactional: el intento fallido se tiene que guardar aunque se conteste con error.
	@Override
	public Sesion entrar(String numero, String nip) {
		Validar.que(numero != null && !numero.isBlank() && nip != null && !nip.isBlank(), "Pon tu número y tu NIP.");
		Integer id = personalDAO.idsPorNumero().get(numero.trim());
		Personal p = id == null ? null : personalDAO.buscar(id).orElse(null);
		Validar.que(p != null && !Boolean.FALSE.equals(p.getActivo()), "Número o NIP incorrecto.");
		EstadoNip estado = firmasDAO.estadoNip(id).orElse(null);
		Validar.que(estado != null, "Todavía no tienes NIP para firmar. Pídeselo a quien lleva Recursos Humanos.");

		LocalDateTime ahora = LocalDateTime.now();
		if (estado.getBloqueado_hasta() != null && estado.getBloqueado_hasta().isAfter(ahora)) {
			throw new IllegalArgumentException("Tu NIP está bloqueado por intentos fallidos hasta las "
					+ estado.getBloqueado_hasta().format(HORA) + ".");
		}
		if (!Nip.coincide(nip, firmasDAO.nipHash(id).orElse(null))) {
			int intentos = (estado.getBloqueado_hasta() != null ? 0 : estado.getIntentos()) + 1;
			if (intentos >= MAX_INTENTOS) {
				firmasDAO.registrarIntento(id, 0, ahora.plusMinutes(MINUTOS_BLOQUEO));
				throw new IllegalArgumentException("NIP incorrecto. Se bloqueó por " + MINUTOS_BLOQUEO + " minutos.");
			}
			firmasDAO.registrarIntento(id, intentos, null);
			int quedan = MAX_INTENTOS - intentos;
			throw new IllegalArgumentException("Número o NIP incorrecto. " + (quedan == 1 ? "Te queda 1 intento." : "Te quedan " + quedan + " intentos."));
		}
		firmasDAO.registrarIntento(id, 0, null);
		return sesion(sesiones.abrir(id), p, estado.getCambiar());
	}

	@Override
	@Transactional
	public Sesion cambiarNip(String token, String nipNuevo) {
		int id = sesiones.personal(token);
		Personal p = persona(id);
		Nip.validar(nipNuevo, p.getNumero());
		Validar.que(!Nip.coincide(nipNuevo, firmasDAO.nipHash(id).orElse(null)), "Pon un NIP distinto al que te dieron.");
		firmasDAO.guardarNip(id, Nip.hashear(nipNuevo), false);
		return sesion(token, p, false);
	}

	@Override
	public void salir(String token) {
		sesiones.cerrar(token);
	}

	@Override
	public List<Pendiente> pendientes(String token) {
		int id = personaLista(token);
		Personal p = persona(id);
		LocalDate hoy = LocalDate.now();
		return extrasDAO.listar(hoy.minusDays(DIAS_PENDIENTES), hoy.plusDays(DIAS_PENDIENTES)).stream()
				.filter(a -> a.getPersonal_id() == id && a.getAceptacion() == null && a.getMinutos() != null && a.getMinutos() > 0)
				.map(a -> new Pendiente(a.getId(), a.getFecha(), a.getMinutos(), a.getMotivo(), a.getAutorizo(), a.getFecha().isBefore(hoy),
						!a.getFecha().isBefore(hoy), texto(p, a, "ACEPTO"), texto(p, a, "RECHAZO")))
				.toList();
	}

	@Override
	public FirmaExtra firmar(String token, int autorizacionId, FirmaRequest datos, String equipo) {
		int id = personaLista(token);
		Validar.que(datos != null, "Faltan los datos de la firma.");
		Validar.opcion(datos.decision(), DECISIONES, "La respuesta");
		byte[] png = png(datos.firma_png());
		String trazos = trazos(datos.trazos());

		candado.lock();
		try {
			return new TransactionTemplate(transacciones).execute(tx -> {
				AutorizacionExtra a = extrasDAO.buscar(autorizacionId)
						.orElseThrow(() -> new NoEncontradoException("La autorización " + autorizacionId + " no existe."));
				Validar.que(a.getPersonal_id() == id, "Esa autorización no es tuya.");
				Validar.que(a.getAceptacion() == null, "Esa autorización ya tiene respuesta.");
				Validar.que(Objects.equals(a.getMinutos(), datos.minutos()),
						"La autorización cambió mientras firmabas. Revísala de nuevo antes de firmar.");
				LocalDateTime ahora = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
				Validar.que(!"RECHAZO".equals(datos.decision()) || !a.getFecha().isBefore(ahora.toLocalDate()),
						"Ese tiempo extra ya se trabajó: no se puede rechazar.");
				Personal p = persona(id);

				FirmaExtra f = new FirmaExtra();
				f.setAutorizacion_id(a.getId());
				f.setPersonal_id(id);
				f.setDecision(datos.decision());
				f.setMinutos(a.getMinutos());
				f.setEquipo(equipo == null ? null : equipo.substring(0, Math.min(equipo.length(), 200)));
				f.setCreado(ahora);
				f.setHash_anterior(firmasDAO.ultimoHash().orElse(HASH_INICIAL));
				f.setDocumento(documento(f, p, a, texto(p, a, datos.decision()), Nip.sha256(png), Nip.sha256(trazos)));
				f.setHash(Nip.sha256(f.getDocumento()));
				f.setId(firmasDAO.insertar(f, png, trazos));

				a.setAceptacion(datos.decision());
				a.setAceptacion_fecha(ahora);
				a.setAceptacion_medio("FIRMA_DIGITAL");
				a.setAceptacion_nota("Firmó en pantalla · huella " + f.getHash().substring(0, 12));
				a.setAceptacion_firma_id(f.getId());
				extrasDAO.guardarAceptacion(a);
				return f;
			});
		} finally {
			candado.unlock();
		}
	}

	// ==================== Consulta y verificación ====================

	@Override
	public List<FirmaExtra> firmasDe(int autorizacionId) {
		return firmasDAO.porAutorizacion(autorizacionId);
	}

	@Override
	public FirmaExtra firma(long id) {
		return firmasDAO.buscar(id).orElseThrow(() -> new NoEncontradoException("La firma " + id + " no existe."));
	}

	@Override
	public byte[] imagen(long id) {
		return firmasDAO.imagen(id).orElseThrow(() -> new NoEncontradoException("La firma " + id + " no existe."));
	}

	/**
	 * Recalcula cada hash y la cadena: si alguien cambió el texto, la decisión, los minutos, la imagen o los trazos de una
	 * firma, o borró una de en medio, sale aquí. Borrar la última no rompe la cadena, pero su autorización queda apuntando
	 * a una firma que no existe y eso también se avisa.
	 */
	@Override
	public Verificacion verificar() {
		List<String> errores = new ArrayList<>();
		int[] cuenta = { 0, 0 };
		String[] anterior = { HASH_INICIAL };
		firmasDAO.recorrer(c -> {
			FirmaExtra f = c.firma();
			cuenta[0]++;
			List<String> mal = new ArrayList<>();
			if (!Nip.sha256(f.getDocumento()).equals(f.getHash())) mal.add("el documento no coincide con su hash");
			if (!anterior[0].equals(f.getHash_anterior())) mal.add("la cadena está rota (falta o cambió la firma anterior)");
			try {
				JsonNode d = json.readTree(f.getDocumento());
				if (!anterior[0].equals(d.path("hash_anterior").asText())) mal.add("el hash anterior del documento no coincide");
				if (!Nip.sha256(c.png()).equals(d.path("firma_png_sha256").asText())) mal.add("la imagen de la firma cambió");
				if (!Nip.sha256(c.trazos()).equals(d.path("trazos_sha256").asText())) mal.add("los trazos de la firma cambiaron");
				if (d.path("autorizacion_id").asInt() != f.getAutorizacion_id() || d.path("personal_id").asInt() != f.getPersonal_id()
						|| !d.path("decision").asText().equals(f.getDecision()) || d.path("minutos").asInt() != f.getMinutos()) {
					mal.add("los datos de la fila no son los del documento");
				}
			} catch (Exception e) {
				mal.add("el documento no se puede leer");
			}
			if (mal.isEmpty()) cuenta[1]++;
			else errores.add("Firma " + f.getId() + ": " + String.join(", ", mal) + ".");
			anterior[0] = f.getHash();
		});
		for (Integer a : firmasDAO.autorizacionesSinFirma()) {
			errores.add("Autorización " + a + ": dice que se firmó en pantalla, pero su firma ya no existe.");
		}
		return new Verificacion(cuenta[0], cuenta[1], errores);
	}

	// ==================== Auxiliares ====================

	private Personal persona(int id) {
		return personalDAO.buscar(id).orElseThrow(() -> new NoEncontradoException("La persona " + id + " no existe."));
	}

	/** Persona de la sesión, que ya puso su propio NIP. */
	private int personaLista(String token) {
		int id = sesiones.personal(token);
		Optional<EstadoNip> estado = firmasDAO.estadoNip(id);
		Validar.que(estado.isPresent() && !estado.get().getCambiar(), "Primero pon tu propio NIP.");
		return id;
	}

	private Sesion sesion(String token, Personal p, boolean cambiar) {
		return new Sesion(token, p.getId(), p.getNombre(), cambiar, SesionesTrabajador.DURACION.toSeconds());
	}

	/** El texto que la persona ve y firma. Va dentro del documento hasheado tal cual. */
	static String texto(Personal p, AutorizacionExtra a, String decision) {
		String cuando = a.getFecha().format(FECHA_LARGA);
		String tiempo = duracion(a.getMinutos());
		String motivo = a.getMotivo() == null || a.getMotivo().isBlank() ? "" : " (" + a.getMotivo().trim() + ")";
		String autorizo = a.getAutorizo() == null || a.getAutorizo().isBlank() ? "" : ", autorizado por " + a.getAutorizo().trim();
		boolean trabajado = a.getFecha().isBefore(LocalDate.now());
		if ("RECHAZO".equals(decision)) {
			return "Yo, " + p.getNombre() + ", no acepto laborar " + tiempo + " de tiempo extraordinario el " + cuando + motivo + autorizo
					+ ". El tiempo extraordinario es voluntario (artículo 68 de la Ley Federal del Trabajo).";
		}
		return "Yo, " + p.getNombre() + ", " + (trabajado ? "manifiesto que laboré de manera voluntaria " : "acepto de manera voluntaria laborar ")
				+ tiempo + " de tiempo extraordinario el " + cuando + motivo + autorizo + ". Sé que no estoy obligado a trabajar más del "
				+ "tiempo permitido por la ley y que este tiempo se me pagará conforme a los artículos 66 a 68 de la Ley Federal del Trabajo.";
	}

	static String duracion(int minutos) {
		int h = minutos / 60, m = minutos % 60;
		if (h == 0) return m + " min";
		return h + (h == 1 ? " hora" : " horas") + (m == 0 ? "" : " " + m + " min");
	}

	/** JSON con orden fijo de lo que se firma. Se guarda el texto exacto que se hasheó, así la verificación no depende del formato. */
	private String documento(FirmaExtra f, Personal p, AutorizacionExtra a, String texto, String shaPng, String shaTrazos) {
		Map<String, Object> d = new LinkedHashMap<>();
		d.put("version", 1);
		d.put("tipo", "ACEPTACION_TIEMPO_EXTRA");
		d.put("autorizacion_id", a.getId());
		d.put("personal_id", p.getId());
		d.put("numero", p.getNumero());
		d.put("nombre", p.getNombre());
		d.put("fecha", a.getFecha().toString());
		d.put("minutos", a.getMinutos());
		d.put("motivo", a.getMotivo());
		d.put("autorizo", a.getAutorizo());
		d.put("decision", f.getDecision());
		d.put("texto", texto);
		d.put("firmado", f.getCreado().toString());
		d.put("equipo", f.getEquipo());
		d.put("firma_png_sha256", shaPng);
		d.put("trazos_sha256", shaTrazos);
		d.put("hash_anterior", f.getHash_anterior());
		try {
			return json.writeValueAsString(d);
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private static byte[] png(String dataUrl) {
		Validar.que(dataUrl != null && !dataUrl.isBlank(), "Falta la firma.");
		String b64 = dataUrl.startsWith("data:") ? dataUrl.substring(dataUrl.indexOf(',') + 1) : dataUrl;
		byte[] png;
		try {
			png = Base64.getDecoder().decode(b64);
		} catch (IllegalArgumentException e) {
			throw new IllegalArgumentException("La imagen de la firma no es válida.");
		}
		Validar.que(png.length > 8 && (png[0] & 0xFF) == 0x89 && png[1] == 'P' && png[2] == 'N' && png[3] == 'G',
				"La imagen de la firma debe ser PNG.");
		Validar.que(png.length <= MAX_PNG, "La imagen de la firma es demasiado grande.");
		return png;
	}

	/** Los trazos de signature_pad (toData): [{ points: [{x, y, time, pressure}...] }...]. */
	private String trazos(String trazos) {
		Validar.que(trazos != null && trazos.length() <= MAX_TRAZOS, "Faltan los trazos de la firma.");
		int puntos = 0;
		try {
			for (JsonNode t : json.readTree(trazos)) puntos += t.path("points").size();
		} catch (Exception e) {
			throw new IllegalArgumentException("Los trazos de la firma no son válidos.");
		}
		Validar.que(puntos >= MIN_PUNTOS, "La firma está vacía o es muy corta. Firma de nuevo.");
		return trazos;
	}
}
