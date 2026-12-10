package com.checador.seguridad;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Quién puede llamar un endpoint de /rh/checador (lo revisa {@link Autenticacion}).
 *
 * Sin anotación: un GET lo puede cualquiera con sesión (CONSULTA) y lo demás (POST, PUT, DELETE) pide ENCARGADO.
 * En la clase: cambia el rol de sus POST, PUT y DELETE (sus GET siguen siendo de CONSULTA).
 * En el método: manda sobre todo lo anterior, también en un GET.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.METHOD, ElementType.TYPE })
public @interface Acceso {

	Rol value() default Rol.CONSULTA;

	/** Sin sesión: el login y la pantalla del trabajador (que se identifica con su NIP). */
	boolean publico() default false;

	/** Se puede llamar aunque la persona todavía tenga que cambiar la contraseña que le dieron. */
	boolean conContrasenaTemporal() default false;
}
