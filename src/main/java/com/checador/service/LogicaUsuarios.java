package com.checador.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.checador.DAO.PersonalDAO;
import com.checador.DAO.UsuariosDAO;
import com.checador.POJO.Personal;
import com.checador.POJO.UsuarioChecador;
import com.checador.seguridad.Rol;
import com.checador.seguridad.SesionesUsuario;
import com.checador.seguridad.SesionesUsuario.Usuario;
import com.checador.util.NoEncontradoException;
import com.checador.util.Nip;
import com.checador.util.Validar;

/**
 * Login del sistema: número de empleado + contraseña. 5 intentos fallidos bloquean 15 minutos (igual que el NIP).
 * Mientras no haya ningún administrador (instalación nueva) se puede crear el primero desde la pantalla de entrada.
 */
@Service
public class LogicaUsuarios {

	public static final int MAX_INTENTOS = 5;
	public static final int MINUTOS_BLOQUEO = 15;
	private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

	/** Lo que recibe el front al entrar (el token va en Authorization: Bearer). */
	public record Sesion(String token, int personal_id, String numero, String nombre, String rol, boolean cambiar) {
		static Sesion de(String token, Usuario u) {
			return new Sesion(token, u.personalId(), u.numero(), u.nombre(), u.rol().name(), u.cambiar());
		}
	}

	@Autowired UsuariosDAO usuariosDAO;
	@Autowired PersonalDAO personalDAO;
	@Autowired SesionesUsuario sesiones;

	/** Contraseña: 8 a 72 caracteres, no el mismo repetido ni el número de empleado. Igual en el front (validarContrasena). */
	static void validarContrasena(String c, String numero) {
		Validar.que(c != null && c.length() >= 8, "La contraseña debe tener al menos 8 caracteres.");
		Validar.que(c.length() <= 72, "La contraseña puede tener máximo 72 caracteres.");
		Validar.que(!c.chars().allMatch(x -> x == c.charAt(0)), "La contraseña no puede ser el mismo carácter repetido.");
		Validar.que(numero == null || !c.trim().equalsIgnoreCase(numero.trim()), "La contraseña no puede ser tu número de empleado.");
	}

	public boolean primerUso() {
		return usuariosDAO.administradores() == 0;
	}

	public List<UsuarioChecador> listar() {
		return usuariosDAO.listar();
	}

	public Sesion entrar(String numero, String contrasena) {
		Validar.que(numero != null && !numero.isBlank() && contrasena != null && !contrasena.isEmpty(), "Pon tu número y tu contraseña.");
		Integer id = personalDAO.idsPorNumero().get(numero.trim());
		Personal p = id == null ? null : personalDAO.buscar(id).orElse(null);
		UsuarioChecador u = p == null || Boolean.FALSE.equals(p.getActivo()) ? null : usuariosDAO.buscar(id).orElse(null);
		Validar.que(u != null, "Número o contraseña incorrectos.");

		LocalDateTime ahora = LocalDateTime.now();
		if (u.getBloqueado_hasta() != null && u.getBloqueado_hasta().isAfter(ahora)) {
			throw new IllegalArgumentException("Tu usuario está bloqueado por intentos fallidos hasta las " + u.getBloqueado_hasta().format(HORA) + ".");
		}
		if (!Nip.coincide(contrasena, usuariosDAO.contrasenaHash(id).orElse(null))) {
			int intentos = (u.getBloqueado_hasta() != null ? 0 : u.getIntentos()) + 1;
			if (intentos >= MAX_INTENTOS) {
				usuariosDAO.registrarIntento(id, 0, ahora.plusMinutes(MINUTOS_BLOQUEO));
				throw new IllegalArgumentException("Contraseña incorrecta. Se bloqueó por " + MINUTOS_BLOQUEO + " minutos.");
			}
			usuariosDAO.registrarIntento(id, intentos, null);
			int quedan = MAX_INTENTOS - intentos;
			throw new IllegalArgumentException("Número o contraseña incorrectos. " + (quedan == 1 ? "Te queda 1 intento." : "Te quedan " + quedan + " intentos."));
		}
		usuariosDAO.registrarAcceso(id);
		return abrir(p, u.getRol(), Boolean.TRUE.equals(u.getCambiar()));
	}

	/** Instalación nueva: el primer administrador. Si el número ya es de un empleado, se usa esa persona. */
	@Transactional
	public synchronized Sesion primerAdministrador(String numero, String nombre, String contrasena) {
		Validar.que(primerUso(), "Ya hay un administrador. Entra con tu número y contraseña.");
		Validar.texto(numero, 10, "el número de empleado");
		numero = numero.trim();
		validarContrasena(contrasena, numero);
		Integer id = personalDAO.idsPorNumero().get(numero);
		Personal p;
		if (id == null) {
			Validar.texto(nombre, 120, "el nombre");
			p = new Personal(null, numero, nombre.trim(), null, true);
			p.setPuesto("Administrativo");
			p.setId(personalDAO.crear(p));
		} else {
			p = personalDAO.buscar(id).orElseThrow();
			Validar.que(!Boolean.FALSE.equals(p.getActivo()), "El empleado " + numero + " está dado de baja.");
		}
		usuariosDAO.guardar(p.getId(), Rol.ADMINISTRADOR.name(), Nip.hashear(contrasena), false);
		usuariosDAO.registrarAcceso(p.getId());
		return abrir(p, Rol.ADMINISTRADOR.name(), false);
	}

	@Transactional
	public Sesion cambiarContrasena(String token, String actual, String nueva) {
		Usuario u = sesiones.usuario(token);
		Validar.que(Nip.coincide(actual, usuariosDAO.contrasenaHash(u.personalId()).orElse(null)), "La contraseña actual no es correcta.");
		validarContrasena(nueva, u.numero());
		Validar.que(!nueva.equals(actual), "Pon una contraseña distinta a la actual.");
		usuariosDAO.cambiarContrasena(u.personalId(), Nip.hashear(nueva), false);
		Usuario listo = new Usuario(u.personalId(), u.numero(), u.nombre(), u.rol(), false);
		sesiones.cerrarDe(u.personalId());
		String nuevo = sesiones.abrir(listo);
		return Sesion.de(nuevo, listo);
	}

	public void salir(String token) {
		sesiones.cerrar(token);
	}

	/** Desde Empleados: da acceso, cambia el rol o reinicia la contraseña (queda temporal: la persona pone una suya al entrar). */
	@Transactional
	public UsuarioChecador asignar(int personalId, String rolTexto, String contrasena) {
		Personal p = personalDAO.buscar(personalId).orElseThrow(() -> new NoEncontradoException("La persona " + personalId + " no existe."));
		Validar.que(!Boolean.FALSE.equals(p.getActivo()), "No se puede dar acceso a una persona dada de baja.");
		Rol rol = Rol.de(rolTexto);
		Validar.que(rol != null, "El rol debe ser ADMINISTRADOR, ENCARGADO o CONSULTA.");
		UsuarioChecador actual = usuariosDAO.buscar(personalId).orElse(null);
		String limpia = contrasena == null || contrasena.isEmpty() ? null : contrasena;
		Validar.que(actual != null || limpia != null, "Pon una contraseña para darle acceso.");
		if (actual != null && Rol.ADMINISTRADOR.name().equals(actual.getRol()) && rol != Rol.ADMINISTRADOR) ultimoAdministrador();
		if (limpia != null) validarContrasena(limpia, p.getNumero());
		usuariosDAO.guardar(personalId, rol.name(), limpia == null ? null : Nip.hashear(limpia), true);
		sesiones.cerrarDe(personalId);
		return usuariosDAO.buscar(personalId).orElseThrow();
	}

	@Transactional
	public void quitar(int personalId) {
		UsuarioChecador actual = usuariosDAO.buscar(personalId).orElseThrow(() -> new NoEncontradoException("Esa persona no tiene acceso."));
		if (Rol.ADMINISTRADOR.name().equals(actual.getRol())) ultimoAdministrador();
		usuariosDAO.quitar(personalId);
		sesiones.cerrarDe(personalId);
	}

	/** Al dar de baja a alguien: no puede ser el único administrador, y sus sesiones se cierran. */
	public void antesDeBaja(int personalId) {
		UsuarioChecador u = usuariosDAO.buscar(personalId).orElse(null);
		if (u != null && Rol.ADMINISTRADOR.name().equals(u.getRol())) ultimoAdministrador();
		sesiones.cerrarDe(personalId);
	}

	private void ultimoAdministrador() {
		Validar.que(usuariosDAO.administradores() > 1, "Es el único administrador: primero da el rol de administrador a otra persona.");
	}

	private Sesion abrir(Personal p, String rol, boolean cambiar) {
		Usuario u = new Usuario(p.getId(), p.getNumero(), p.getNombre(), Rol.valueOf(rol), cambiar);
		return Sesion.de(sesiones.abrir(u), u);
	}
}
