# Guía de Conexión Segura: Seguimiento TC v1.3 (Android ↔ Google Sheets Multiusuario)

Esta guía te permite conectar la app Android **primero contra tu copia Staging** sin modificar una sola línea de `Code.gs`, `Index.html` ni la estructura de `Compras`, `Cuotas_Pagos` y `Diccionarios`. `Api.gs` v2.0 crea automáticamente una pestaña independiente **`Usuarios`** para gestionar accesos por RUT y permisos por persona.

---

## Paso 1: Actualizar `Api.gs` en la COPIA (Staging)

1. Abre tu **copia del Google Sheet (Staging)** → **Extensiones → Apps Script**.
2. Abre el archivo **`Api.gs`** (o créalo con **`+` → Secuencia de comandos → `Api`**) y pega el código completo de `Api.gs` v2.0 de este repositorio → **Guardar (Ctrl + S)**.
3. Selecciona la función **`configurarApiStaging`** y haz clic en **Ejecutar**.
   - Esto verifica la planilla conectada, conserva tu `API_TOKEN` y crea la pestaña **`Usuarios`** con 2 filas plantilla (`admin` y un RUT de ejemplo).
4. **Publicar nueva versión del Web App** (importante cada vez que actualices `Api.gs`):
   - Clic en **Implementar → Gestionar implementaciones → ícono de lápiz (Editar)** → **Versión: Nueva versión** → **Implementar**.
   - *(Así mantienes EXACTAMENTE la misma URL `/exec` y el mismo `API_TOKEN` sin tener que cambiar nada).*

---

## Paso 2: Configurar tus Usuarios Iniciales en la pestaña `Usuarios`

Abre la pestaña **`Usuarios`** en tu Google Sheet (solo tú tienes acceso a esa planilla privada):

| RUT | Nombre | Password | Rol | Personas_Permitidas | Habilitado | Notas |
|---|---|---|---|---|---|---|
| `admin` | `Administrador` | *(tu clave)* | `ADMIN` | `*` | `Si` | Acceso total y gestión de usuarios |
| `19219952-2` *(tu RUT)* | `Joshua` | *(la misma clave)* | `CONSULTA` | `Casa, Joshua, Boda Joshua` | `Si` | Solo lectura |

- **Formato de RUT flexible:** Puedes escribir con o sin puntos/guion (`19.219.952-2`, `19219952-2` o `192199522`); `Api.gs` normaliza automáticamente al iniciar sesión.
- **Claves:** Puedes escribir la clave directo en el Sheet o crear/editar usuarios desde la app Android como **`admin` → Más → Usuarios** (desde la app se guarda automáticamente hasheada como `sha256:...`). También puedes ejecutar **`hashearPasswordsUsuarios()`** en Apps Script si deseas hashear las claves escritas a mano.

---

## Paso 3: Ingresar desde la App Android (`SeguimientoTC-v1.3.0.apk`)

1. Instala **`SeguimientoTC-v1.3.0.apk`** (si vienes de `v1.1` Debug, desinstala `v1.1` por esta única vez; desde `v1.2+` Release todas las actualizaciones se instalan encima).
2. Al abrir te pedirá **Huella / Rostro / PIN**.
3. En la pantalla de Login:
   - Si es primera vez, configura tu URL `/exec` y `API_TOKEN` (o pega un **Código de Conexión Rápida `STC1:...`**).
   - Ingresa con **`admin`** (para crear más usuarios en *Más → Usuarios* y probar edición) o con tu **RUT** (para validar que solo ves `Casa, Joshua, Boda Joshua` en modo **Solo Consulta**).

### Cómo onboardear a familiares (Abuelita, Tía Lore, etc.) en 1 minuto
1. Como **`admin`**, ve a **Más → Usuarios → `+ Nuevo Usuario`**:
   - Ingresa su **RUT**, **Nombre**, **Contraseña**, Rol **`CONSULTA`**, y marca con 1 toque las **Personas que puede ver** (ej. `Casa Abuelita` + `Abuelita`, o `Casa Abuelita` + `Tía Lore`).
2. Ve a **Más → Cuenta y Config** y toca **Copiar Código de Conexión Rápida (`STC1`)**.
3. En el teléfono del familiar, instala el APK, pega el código `STC1:...` en el Login, e ingresa su **RUT + Contraseña**.
   - El servidor filtra en origen: **jamás se descargan a su teléfono los gastos de otras personas**, no puede modificar nada, ni puede ver la URL o Token.

---

## Paso 4: Paso Seguro a Producción (cuando Staging esté 100% aprobado)

1. En tu Google Sheet **real (Producción)** → **Extensiones → Apps Script** → agrega **`Api.gs`** v2.0.
2. Ejecuta **`configurarApiSoloLectura()`** (`API_READ_ONLY = true`, crea pestaña `Usuarios` sin tocar tus datos).
3. Copia tus usuarios en la pestaña **`Usuarios`** de Producción y publica el Web App (`/exec`).
4. Conecta la App Android a Producción y valida que todos los KPIs y filtros por usuario calcen **peso a peso**.
5. Solo cuando estés 100% conforme, ejecuta **`habilitarEscrituraApi()`** en Producción.
