package com.checador.REST;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.checador.POJO.Empresa;
import com.checador.POJO.EstadoNip;
import com.checador.POJO.FirmaExtra;
import com.checador.service.ConfiguracionService;
import com.checador.service.FirmaService;
import com.checador.service.FirmaService.FirmaRequest;
import com.checador.service.FirmaService.Pendiente;
import com.checador.service.FirmaService.Sesion;
import com.checador.service.FirmaService.Verificacion;

import com.checador.seguridad.Acceso;
import com.checador.seguridad.Rol;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Firma del trabajador en pantalla para aceptar o rechazar su tiempo extra. Las rutas /trabajador/** piden el token de
 * la sesión del trabajador en el encabezado X-Sesion-Trabajador (POST /trabajador/sesion con número y NIP).
 */
@RestController
@RequestMapping("/rh/checador")
@Tag(name = "Firma del trabajador")
public class WSFirma {

	static final String ENCABEZADO = "X-Sesion-Trabajador";

	@Autowired FirmaService firmaService;
	@Autowired ConfiguracionService configuracion;

	// ==================== NIP (RH) ====================
	@Acceso(Rol.ADMINISTRADOR)
	@GetMapping("/nips")
	@Operation(summary = "Quién tiene NIP para firmar: [{ personal_id, cambiar, intentos, bloqueado_hasta, actualizado }] (nunca el NIP)")
	public List<EstadoNip> nips() {
		return firmaService.estadosNip();
	}

	@Acceso(Rol.ADMINISTRADOR)
	@PutMapping("/personal/{id}/nip")
	@Operation(summary = "Asigna o reinicia el NIP { nip }: 4 a 6 números; la persona lo cambia por uno suyo antes de firmar")
	public EstadoNip asignarNip(@PathVariable int id, @RequestBody Map<String, String> datos) {
		return firmaService.asignarNip(id, datos == null ? null : datos.get("nip"));
	}

	@Acceso(Rol.ADMINISTRADOR)
	@DeleteMapping("/personal/{id}/nip")
	public ResponseEntity<Void> quitarNip(@PathVariable int id) {
		firmaService.quitarNip(id);
		return ResponseEntity.noContent().build();
	}

	// ==================== Pantalla del trabajador ====================
	@Acceso(publico = true)
	@GetMapping("/trabajador/aviso-privacidad")
	@Operation(summary = "Responsable para el aviso de privacidad de la pantalla de firma (sin sesión): razón social, domicilio, "
			+ "ciudad y quién atiende. No lleva RFC ni registro patronal")
	public Empresa avisoPrivacidad() {
		Empresa e = configuracion.empresa();
		if (e == null) return new Empresa();
		return new Empresa(e.getRazon_social(), null, null, e.getDomicilio(), e.getCiudad(), e.getRepresentante(), e.getCargo_representante());
	}

	@Acceso(publico = true)
	@PostMapping("/trabajador/sesion")
	@Operation(summary = "Entrar con { numero, nip }. 5 intentos fallidos bloquean el NIP 15 minutos")
	public Sesion entrar(@RequestBody Map<String, String> datos) {
		return firmaService.entrar(datos.get("numero"), datos.get("nip"));
	}

	@Acceso(publico = true)
	@DeleteMapping("/trabajador/sesion")
	public ResponseEntity<Void> salir(@RequestHeader(value = ENCABEZADO, required = false) String token) {
		firmaService.salir(token);
		return ResponseEntity.noContent().build();
	}

	@Acceso(publico = true)
	@PutMapping("/trabajador/nip")
	@Operation(summary = "La persona pone su propio NIP { nip }")
	public Sesion cambiarNip(@RequestHeader(value = ENCABEZADO, required = false) String token, @RequestBody Map<String, String> datos) {
		return firmaService.cambiarNip(token, datos.get("nip"));
	}

	@Acceso(publico = true)
	@GetMapping("/trabajador/extras")
	@Operation(summary = "Tiempo extra pendiente de respuesta de la persona (31 días atrás y adelante), con el texto que firmaría")
	public List<Pendiente> pendientes(@RequestHeader(value = ENCABEZADO, required = false) String token) {
		return firmaService.pendientes(token);
	}

	@Acceso(publico = true)
	@PostMapping("/trabajador/extras/{id}/firma")
	@Operation(summary = "Acepta o rechaza firmando: { decision: ACEPTO|RECHAZO, minutos, firma_png (data URL), trazos (JSON de signature_pad) }")
	public FirmaExtra firmar(@RequestHeader(value = ENCABEZADO, required = false) String token, @PathVariable int id,
			@RequestBody FirmaRequest datos, HttpServletRequest req) {
		String navegador = req.getHeader("User-Agent");
		return firmaService.firmar(token, id, datos, req.getRemoteAddr() + (navegador == null ? "" : " · " + navegador));
	}

	// ==================== Consulta y verificación ====================
	@GetMapping("/extras/{id}/firmas")
	@Operation(summary = "Firmas en pantalla de una autorización (la vigente es la de aceptacion_firma_id)")
	public List<FirmaExtra> firmasDe(@PathVariable int id) {
		return firmaService.firmasDe(id);
	}

	@GetMapping("/firmas-extra/verificar")
	@Operation(summary = "Recalcula el SHA-256 de cada firma y la cadena: { total, correctas, errores }")
	public Verificacion verificar() {
		return firmaService.verificar();
	}

	@GetMapping("/firmas-extra/{id}")
	@Operation(summary = "Una firma con el documento exacto que se hasheó")
	public FirmaExtra firma(@PathVariable long id) {
		return firmaService.firma(id);
	}

	@GetMapping(value = "/firmas-extra/{id}/imagen", produces = MediaType.IMAGE_PNG_VALUE)
	public byte[] imagen(@PathVariable long id) {
		return firmaService.imagen(id);
	}
}
