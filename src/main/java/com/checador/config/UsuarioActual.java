package com.checador.config;

import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import com.checador.seguridad.Autenticacion;
import com.checador.seguridad.SesionesUsuario;

/**
 * Quién hace la petición, para creado_por y modificado_por: el id de checador_personal de quien entró con su número y
 * contraseña (lo deja Autenticacion en el request). Sin sesión (el checador, la pantalla del trabajador) queda null.
 */
public final class UsuarioActual {

	private UsuarioActual() {}

	public static SesionesUsuario.Usuario usuario() {
		RequestAttributes a = RequestContextHolder.getRequestAttributes();
		return a == null ? null : (SesionesUsuario.Usuario) a.getAttribute(Autenticacion.ATRIBUTO, RequestAttributes.SCOPE_REQUEST);
	}

	public static Integer id() {
		SesionesUsuario.Usuario u = usuario();
		return u == null ? null : u.personalId();
	}
}
