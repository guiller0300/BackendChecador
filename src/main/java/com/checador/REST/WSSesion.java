package com.checador.REST;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.checador.POJO.UsuarioChecador;
import com.checador.config.UsuarioActual;
import com.checador.seguridad.Acceso;
import com.checador.seguridad.Autenticacion;
import com.checador.seguridad.Rol;
import com.checador.seguridad.SesionesUsuario.Usuario;
import com.checador.service.LogicaUsuarios;
import com.checador.service.LogicaUsuarios.Sesion;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Login del sistema. POST /sesion regresa un token que el front manda en Authorization: Bearer en cada llamada.
 * Los usuarios se dan de alta desde Empleados (solo administradores).
 */
@RestController
@RequestMapping("/rh/checador")
@Tag(name = "Sesión y usuarios")
public class WSSesion {

	@Autowired LogicaUsuarios usuarios;

	private static String texto(Map<String, String> datos, String campo) {
		return datos == null ? null : datos.get(campo);
	}

	@Acceso(publico = true)
	@GetMapping("/sesion/estado")
	@Operation(summary = "{ primer_uso }: true mientras no haya ningún administrador (instalación nueva)")
	public Map<String, Boolean> estado() {
		return Map.of("primer_uso", usuarios.primerUso());
	}

	@Acceso(publico = true)
	@PostMapping("/sesion/primer-administrador")
	@Operation(summary = "Instalación nueva: crea el primer administrador { numero, nombre, contrasena } y entra")
	public Sesion primerAdministrador(@RequestBody Map<String, String> datos) {
		return usuarios.primerAdministrador(texto(datos, "numero"), texto(datos, "nombre"), texto(datos, "contrasena"));
	}

	@Acceso(publico = true)
	@PostMapping("/sesion")
	@Operation(summary = "Entrar con { numero, contrasena }: { token, personal_id, numero, nombre, rol, cambiar }")
	public Sesion entrar(@RequestBody Map<String, String> datos) {
		return usuarios.entrar(texto(datos, "numero"), texto(datos, "contrasena"));
	}

	@Acceso(conContrasenaTemporal = true)
	@GetMapping("/sesion")
	@Operation(summary = "Quién tiene la sesión (para revisar el token guardado al recargar la página)")
	public Map<String, Object> actual() {
		Usuario u = UsuarioActual.usuario();
		return Map.of("personal_id", u.personalId(), "numero", u.numero(), "nombre", u.nombre(), "rol", u.rol().name(), "cambiar", u.cambiar());
	}

	@Acceso(conContrasenaTemporal = true)
	@PutMapping("/sesion/contrasena")
	@Operation(summary = "Cambia la contraseña propia { actual, nueva }; regresa una sesión nueva (las demás se cierran)")
	public Sesion cambiarContrasena(HttpServletRequest request, @RequestBody Map<String, String> datos) {
		return usuarios.cambiarContrasena(Autenticacion.token(request), texto(datos, "actual"), texto(datos, "nueva"));
	}

	@Acceso(conContrasenaTemporal = true)
	@DeleteMapping("/sesion")
	public ResponseEntity<Void> salir(HttpServletRequest request) {
		usuarios.salir(Autenticacion.token(request));
		return ResponseEntity.noContent().build();
	}

	// ==================== Usuarios (administrador) ====================
	@Acceso(Rol.ADMINISTRADOR)
	@GetMapping("/usuarios")
	@Operation(summary = "Quién tiene acceso: [{ personal_id, rol, cambiar, intentos, bloqueado_hasta, ultimo_acceso }] (nunca la contraseña)")
	public List<UsuarioChecador> listar() {
		return usuarios.listar();
	}

	@Acceso(Rol.ADMINISTRADOR)
	@PutMapping("/personal/{id}/usuario")
	@Operation(summary = "Da acceso o lo cambia { rol, contrasena }; con contraseña, queda temporal y la persona pone una suya al entrar")
	public UsuarioChecador asignar(@PathVariable int id, @RequestBody Map<String, String> datos) {
		return usuarios.asignar(id, texto(datos, "rol"), texto(datos, "contrasena"));
	}

	@Acceso(Rol.ADMINISTRADOR)
	@DeleteMapping("/personal/{id}/usuario")
	public ResponseEntity<Void> quitar(@PathVariable int id) {
		usuarios.quitar(id);
		return ResponseEntity.noContent().build();
	}
}
