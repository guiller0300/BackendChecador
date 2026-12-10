# Backend · Checador de estación de servicio 24 h

API del front [ModuloChecador40Hrs](../ModuloChecador40Hrs) (Vue + Quasar): turnos M/V/N, rol semanal,
permisos con topes, tiempo extra y la reforma de 40 horas. También recibe las checadas del
**ZKTeco SenseFace M2F Pro LR** por push ADMS.

Spring Boot 3.5 · Java 21 · JdbcTemplate (mismo estilo POJO / DAO / service / REST del TurboERP) ·
Flyway · MySQL 8.

## Correr

Requiere JDK 21 (`C:\Program Files\Eclipse Adoptium\jdk-21.0.9.10-hotspot`) y Maven.

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.9.10-hotspot"
mvn spring-boot:run
```

Perfiles, igual que TurboERP (`application.properties` elige uno; cada perfil trae su puerto y su base):

| Perfil | Base | Puerto | Uso |
|---|---|---|---|
| **`dev`** (por defecto) | MySQL local `localhost:3306/checador`, usuario `root` | 8183 | Desarrollo. El 8181 y el 8182 los usan TurboERP y TurboERP_ConexionFox |
| `prod` | MySQL del servidor (`DB_URL`, `DB_USUARIO`, `DB_PASSWORD`) | 8181 | Producción |

La contraseña de root no va en los `.properties`: se lee de la variable de entorno `DB_PASSWORD` de tu usuario
de Windows. Se guarda una vez (abre una ventana para escribirla) y después hay que reiniciar el IDE:

```powershell
$c = Get-Credential root; [Environment]::SetEnvironmentVariable("DB_PASSWORD", $c.GetNetworkCredential().Password, "User")
```

La base `checador` se crea sola y Flyway crea las tablas `checador_*` con los catálogos iniciales
(turnos, límites de ley 2026–2030, conceptos de permiso, festivos 2026–2030 y un checador).
El front apunta al puerto con `VITE_API_URL` en su `.env` (`http://localhost:8183` en desarrollo).

- Documentación interactiva: http://localhost:8183/swagger-ui.html (perfil dev)
- Pruebas: `mvn test` (recorre la API como la usa el front y el push ADMS). Corren sobre una base H2 en memoria
  que solo existe durante la prueba (`src/test/resources`), para no tocar tu MySQL; la app nunca arranca con H2.

## API (`/rh/checador`)

| Método | Ruta | Qué hace |
|---|---|---|
| GET | `/catalogos` | `{ relojes, turnos, horarios, personal, asignaciones, festivos, reglas, limites_ley, conceptos_permiso, cambios_turno, empresa }` |
| GET | `/checadas?desde&hasta` | `[{ personal_id, fecha, hora, ip, reloj_id, estado, verificacion }]` (fechas inclusivas) |
| GET · POST · PUT · DELETE | `/permisos[/{id}]` | Permisos con `partes: [{ concepto_id, minutos }]` |
| GET · POST · PUT · DELETE | `/extras[/{id}]` | Tiempo extra autorizado (uno por persona y día; un POST repetido actualiza) |
| PUT | `/extras/{id}/aceptacion` | Aceptación del trabajador: `ACEPTO`, `RECHAZO` (solo lo que aún no se trabaja) o `null` (pendiente); medio `FIRMA`, `DIGITAL` u `OTRO`. No se puede si la persona la firmó en pantalla |
| GET | `/nips` · PUT · DELETE `/personal/{id}/nip` | NIP para firmar en pantalla (V9): estado sin el NIP / RH lo asigna o reinicia `{ nip }` (la persona lo cambia al entrar) / lo quita. PBKDF2-SHA256 con sal; 5 intentos fallidos lo bloquean 15 min |
| POST · DELETE | `/trabajador/sesion` | La persona entra con `{ numero, nip }` → `{ token, cambiar_nip }` (5 min sin uso). Las rutas `/trabajador/**` piden `X-Sesion-Trabajador: token` |
| PUT · GET | `/trabajador/nip` · `/trabajador/extras` | Pone su propio NIP / su extra pendiente con el texto que firmaría |
| POST | `/trabajador/extras/{id}/firma` | `{ decision: ACEPTO\|RECHAZO, minutos, firma_png, trazos }`: guarda el documento firmado con su SHA-256 encadenado a la firma anterior (`checador_firmas_extra`, solo se inserta) y marca la autorización con medio `FIRMA_DIGITAL` |
| GET | `/extras/{id}/firmas` · `/firmas-extra/{id}[/imagen]` · `/firmas-extra/verificar` | Firmas de una autorización / documento o PNG de una firma / recalcula hashes y cadena: `{ total, correctas, errores }` |
| PUT | `/turnos` | Lista completa; el orden es el de la rotación |
| GET · POST · PUT | `/horarios[/{id}]` | `dias: { 0..6: { entrada, salida, comidaMin } \| null }`, `origen` MANUAL/ROL |
| GET · POST · PUT | `/relojes[/{id}]` | Checadores; `serie` = SN para el push ADMS |
| POST | `/asignaciones` | `{ personal_id, horario_id, desde }` → cierra la vigencia anterior y regresa todas |
| PUT | `/reglas` | `{ reglas, limites_ley }` (cada regla conserva su tipo; `criterioTopeSemanal` solo acepta `UNIFORME` o `PROPORCIONAL`) |
| PUT | `/conceptos-permiso` | Lista completa; los que faltan se borran o, si ya se usaron, se desactivan |
| GET · PUT | `/festivos` | Días de descanso obligatorio |
| GET · POST | `/cambios-turno` | Bitácora de cambios de turno (V6): INTERCAMBIO, COBERTURA, DEVOLUCION (`devuelve_id`), MOVER_DESCANSO (`fecha_descanso`). `autorizo` obligatorio; no doble turno ni el mismo turno dos veces |
| PUT | `/cambios-turno/{id}/cancelar` | `{ motivo }`. No se borra; un intercambio ya devuelto se cancela después de su devolución |
| GET · POST · PUT | `/personal[/{id}]` | Personal; `numero` = ID de usuario en el checador (único). Campos opcionales `puesto`, `fecha_ingreso`, `salario_diario` (V4) |
| GET · PUT | `/empresa` | Datos del patrón para los reportes (V8): `razon_social`, `rfc`, `registro_patronal`, `domicilio`, `ciudad`, `representante`, `cargo_representante` |
| POST | `/reportes/registro-jornada?formato=pdf\|xlsx` | Registro electrónico de la jornada (art. 132 fr. XXXIV LFT). Cuerpo `{ desde, hasta, personal_ids, dias }`; máximo 93 días |
| POST | `/reportes/jornada-semanal?formato=pdf\|xlsx` | Jornada semanal y tiempo extra (arts. 59, 61, 66-68 LFT). Cuerpo `{ desde, hasta, personal_ids, semanas, notas }` calculado por el front; máximo 93 días |
| POST | `/reportes/descansos-festivos?formato=pdf\|xlsx` | Descansos, domingos y festivos trabajados (arts. 69, 71, 73-75 LFT). Cuerpo `{ desde, hasta, personal_ids, dias }` calculado por el front; máximo 93 días |
| GET | `/reportes/vacaciones?personal_ids=1,2&fecha=` | Saldo de vacaciones por antigüedad (arts. 76 y 81 LFT) de cada persona, en JSON. Cálculo en `service/Vacaciones.java` con los permisos de día completo del concepto Vacaciones (VAC) |
| GET | `/reportes/constancia-vacaciones?personal_ids=1,2&fecha=` | Constancia anual de antigüedad y vacaciones (art. 81 LFT), una hoja por persona para firma (PDF). Pide domicilio, ciudad y quién firma |
| POST | `/reportes/incidencias-nomina?formato=xlsx` | Incidencias para nómina (respaldo del art. 804 fr. II y IV LFT): totales del periodo por persona, horas en decimal. Cuerpo `{ desde, hasta, personal_ids, personas, notas }` calculado por el front; solo Excel; máximo 93 días |
| POST | `/reportes/faltas-permisos?formato=pdf\|xlsx` | Faltas, permisos e incapacidades (arts. 42 fr. II, 47 fr. X y 784 fr. III LFT). Cuerpo `{ desde, hasta, personal_ids, dias }` calculado por el front; máximo 93 días |
| GET | `/reportes/acuerdo-registro?personal_ids=1,2&fecha=` | Acuerdo del registro para firma, una hoja por persona (PDF) |

Los errores regresan `{ "message": "..." }`, que es lo que muestra el aviso del front.
El cálculo de asistencia (retardos, comida, extra doble/triple, topes) sigue en el motor del front
(`src/motor/`); el backend guarda la checada cruda y nunca la modifica.

## Auditoría (`V10__auditoria.sql`)

- Todas las tablas `checador_*` tienen `activo`, `creado`, `creado_por`, `modificado`, `modificado_por`.
- `creado_por` / `modificado_por`: id de `checador_personal` de quien tiene la sesión (`config/UsuarioActual`, lo toma
  del token). Lo que escribe la pantalla del trabajador o el checador queda en `NULL`. (El comentario de V10 todavía
  habla del encabezado del ERP: no se edita para no cambiar su checksum de Flyway.)
- Los `DELETE` de la API son borrado lógico (`activo = 0` + `modificado_por`); el SQL no usa `DELETE FROM`.
  Helpers en `DAO/BaseJDBC`: `desactivar(...)`, `MODIFICADO`, `sincronizar(...)` para catálogos con llave natural.
- Detalle por tabla en `docs/DISENO.md` del front ("Auditoría y borrado lógico").

## Login (`V11__usuarios.sql`, paquete `seguridad/`)

- Todo `/rh/checador/**` pide `Authorization: Bearer <token>` (interceptor `seguridad/Autenticacion`): sin token → 401,
  sin el rol → 403. `/iclock` (push del checador) y los archivos del front quedan fuera.
- Roles `CONSULTA` < `ENCARGADO` < `ADMINISTRADOR`. Sin anotación: GET = Consulta, lo demás = Encargado. `@Acceso` en la
  clase cambia sus POST/PUT/DELETE (`WSConfiguracion` → Administrador, `WSReportes` → Consulta); en el método manda sobre
  todo (`@Acceso(publico = true)` para el login y `/trabajador/**`).
- Sesiones en memoria (`SesionesUsuario`), 12 h sin uso (`checador.sesion.horas`). Contraseñas con PBKDF2 (`util/Nip`).
- Endpoints: `GET /sesion/estado` (¿instalación nueva?), `POST /sesion/primer-administrador`, `POST /sesion`,
  `GET /sesion`, `PUT /sesion/contrasena`, `DELETE /sesion`; administrador: `GET /usuarios`,
  `PUT|DELETE /personal/{id}/usuario`.
- Pruebas: `ApiChecadorTest` abre una sesión de administrador para todas las peticiones (`ConSesion`);
  `loginYRoles` recorre el login, los roles, el bloqueo y el último administrador.

## Reportes (JasperReports)

Plantillas en `src/main/resources/reportes/*.jrxml` (JasperReports 6.21, la misma línea que TurboERP y TurboRH; se
editan con Jaspersoft Studio 6). `GeneradorReportes` las compila la primera vez que se usan y exporta a PDF (OpenPDF,
fuente DejaVu Sans incrustada) o a Excel (una sola hoja, sin firmas).

- **`registro_jornada.jrxml`**: una persona por hoja. Las checadas salen de `checador_marcas` tal como llegaron del
  equipo; entrada, comida, salida, horas, estado e incidencias son la lectura del motor del front (`dias` en el cuerpo,
  armado por `src/motor/reportes.js`). Si `dias` viene vacío salen solo los días con checadas. El pie trae una huella
  SHA-256 de las checadas incluidas: si se genera otra vez el mismo periodo y las mismas personas y sale igual, no cambiaron.
- **`jornada_semanal.jrxml`**: un renglón por persona y semana con tope, trabajado, extra (autorizado, por máximo
  diario, por tope, pagable, dobles, triples, sin autorizar) y alertas de ley; totales por persona. Los minutos vienen
  calculados por el motor del front (`semanas`); el backend solo da formato. Semanas con alerta resaltadas.
- **`descansos_festivos.jrxml`**: por persona, los domingos, descansos y festivos trabajados, los festivos descansados y
  los días seguidos sin descanso (resaltados), con las checadas de cada día y totales.
- **`faltas_permisos.jrxml`**: por persona, cada falta y cada permiso (día completo o por horas) con su concepto y el
  tiempo con goce, sin goce o como trabajado; las incapacidades aparte. Faltas resaltadas, y en rojo desde la cuarta
  en 30 días (art. 47 fr. X). Totales por persona.
- **`constancia_vacaciones.jrxml`**: una hoja por persona con su antigüedad, los días del último año cumplido, la prima
  vacacional (regla `primaVacacional`), la fecha límite para disfrutarlos y el saldo por año (vencidos resaltados), con firmas.
- **`incidencias_nomina.jrxml`**: solo Excel; un renglón por persona con los totales del periodo de pago (horas en
  decimal para que Excel las sume) y el encabezado congelado.
- La leyenda del pie cambia si la regla `registrarComida` está apagada (la comida no se checa).
- **`acuerdo_registro.jrxml`**: el texto de las cláusulas vive en la plantilla. Revísenlo con su abogado laboral.

Las pruebas (`mvn test`) dejan los archivos generados en `target/reportes-prueba/` para revisarlos a ojo.

## Checador ZKTeco (push ADMS)

1. En **Checadores** captura el número de serie (SN) del equipo y déjalo activo.
2. En el equipo: *Comunicación › Servidor en la nube (ADMS)* → dirección = IP de este servidor,
   puerto = 8181, sin HTTPS.
3. El equipo llama a `/iclock/cdata` y `/iclock/getrequest`; cada checada llega como línea ATTLOG
   (ID, fecha-hora, estado 0–5, modo de verificación) y se guarda en `checador_marcas`
   (sin duplicados aunque el equipo reenvíe su memoria).

**Diagnóstico** (`checador.adms.diagnostico=true`, activo en `dev`): todo lo que manda el equipo a `/iclock/*` y lo que
se le contesta queda en `logs/adms-diagnostico.log` (los tabuladores se ven como `⇥`). Sirve para ver en la instalación
qué rutas usa el firmware, el formato real de ATTLOG y los códigos de verificación. No guarda biometría ni fotos
(BIODATA, ATTPHOTO...), solo su tamaño; rota a `.1` al pasar de 10 MB. Apágalo cuando el equipo ya funcione.
Las rutas `/iclock/*` que el backend no atiende (firmwares con push más nuevo: `registry`, `push`, `ping`...) se
contestan `OK` para que el equipo no se quede reintentando y salen como aviso en el log.

Si el equipo no habla ADMS o hay que recuperar checadas, el front trae `npm run checador:tcp -- <ip> --enviar
http://localhost:8183`: las lee por TCP 4370 y las sube a este mismo `/iclock/cdata` (sin duplicar).

Un equipo con SN desconocido o inactivo recibe 403 y conserva sus checadas hasta que se dé de alta
(en el log aparece su SN). Para la instalación puedes poner `checador.adms.auto-registrar=true` y que
se registre solo.

Simular una checada sin el equipo (perfil dev; usa el SN de un checador dado de alta y el número de un empleado):

```powershell
$hora = Get-Date -Format "yyyy-MM-dd HH:mm:ss"
Invoke-RestMethod -Method Post -Uri "http://localhost:8183/iclock/cdata?SN=TU_SN&table=ATTLOG" -Body "101`t$hora`t0`t15`t0`t0"
```

**Pendiente de confirmar en sitio** (ver `docs/DISENO.md` §7 del front): firmware del SenseFace y que
tenga ADMS clásico (`/iclock/cdata`), los códigos de modo de verificación (rostro = 15 y palma = 25
en el push de ZKTeco) y que los estados *Salida a descanso / Regreso de descanso* estén activos.

## Estructura

```
src/main/java/com/checador
├── POJO/      objetos JSON (mismos nombres de campo que el front)
├── DAO/       interfaces + JDBC* con JdbcTemplate
├── service/   interfaces + Logica* (validaciones y reglas)
├── REST/      WS* (controladores) y WSIclock (push ADMS)
└── config/    CORS, formato de horas y errores
src/main/resources/db/migration   V1 esquema, V2 catálogos iniciales
```

Con login (ver arriba), pero sin HTTPS: el token y las contraseñas viajan en claro por la red de la estación. Si se
expone fuera de esa red, ponerlo detrás de HTTPS.
