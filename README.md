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
| PUT | `/extras/{id}/aceptacion` | Aceptación del trabajador: `ACEPTO`, `RECHAZO` (solo lo que aún no se trabaja) o `null` (pendiente); medio `FIRMA`, `DIGITAL` u `OTRO` |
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
| GET | `/reportes/acuerdo-registro?personal_ids=1,2&fecha=` | Acuerdo del registro para firma, una hoja por persona (PDF) |

Los errores regresan `{ "message": "..." }`, que es lo que muestra el aviso del front.
El cálculo de asistencia (retardos, comida, extra doble/triple, topes) sigue en el motor del front
(`src/motor/`); el backend guarda la checada cruda y nunca la modifica.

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

Sin autenticación por ahora (igual que el ERP); si se expone fuera de la red de la estación hay que
agregarla.
