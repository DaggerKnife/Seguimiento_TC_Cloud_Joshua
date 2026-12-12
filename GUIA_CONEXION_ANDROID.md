# Guía de Conexión Segura: Seguimiento TC (Android ↔ Google Sheets)

Esta guía te permite conectar la app Android **primero contra tu copia Staging** sin modificar una sola línea de `Code.gs`, `Index.html` ni de la estructura del Google Sheet.

---

## Paso 1: Instalar `Api.gs` en la COPIA (Staging)

1. Abre tu **copia del Google Sheet** (Staging).
2. Ve a **Extensiones → Apps Script**.
3. En el panel izquierdo (Archivos), haz clic en **`+` → Secuencia de comandos** y nómbralo **`Api`** (quedará `Api.gs`).
4. Borra el contenido vacío y pega el código completo de `Api.gs` de este repositorio.
5. Guarda (**Ctrl + S**).
   > **Nota:** NO necesitas modificar `Code.gs` ni `Index.html`. Todo funciona por separado a través de `doPost(e)`.

---

## Paso 2: Generar Token y Verificar Planilla Enlazada

1. En la barra superior del editor de Apps Script, selecciona la función **`configurarApiStaging`** y haz clic en **Ejecutar**.
2. La primera vez te pedirá autorizar permisos de Google Sheets (normal en tu propia cuenta).
3. Abre el **Registro de ejecución** (abajo) y copia el **`API_TOKEN`** generado (ej. `STC-A1B2C3...`).
   - Verifica en el log que **Planilla conectada** muestre el nombre exacto de tu **copia Staging**.

---

## Paso 3: Publicar el Web App de Staging

1. Arriba a la derecha, clic en **Implementar → Nueva implementación**.
2. Tipo: **Aplicación web**.
3. Configuración:
   - **Descripción:** `API Android Staging v1.0`
   - **Ejecutar como:** `Yo` (tu cuenta de Google)
   - **Quién tiene acceso:** `Cualquier persona` *(necesario para que Android pueda enviar POST sin OAuth web; la seguridad la garantiza el `API_TOKEN` obligatorio en cada petición)*.
4. Clic en **Implementar** y copia la **URL de la aplicación web** (termina en `/exec`).

---

## Paso 4: Conectar la App Android en Staging

1. Instala `SeguimientoTC-v1.0.apk` en tu celular.
2. Abre la app → pestaña **Más / Config** → **Conexión Google Sheets**.
3. Pega la **URL `/exec`** de Staging y el **`API_TOKEN`**.
4. Toca **Probar conexión** (verás el nombre de tu hoja Staging y conteo de compras/cuotas) y luego **Sincronizar ahora**.
5. Realiza pruebas completas en Staging:
   - Compara los 6 KPIs con tu Dashboard web.
   - Cambia el estado de una cuota (`PENDIENTE` → `PAGADO` y de vuelta).
   - Registra una compra con cuotas y un pago dividido.
   - Edita y elimina esa compra de prueba y verifica en el Sheet que todo quedó limpio.

---

## Paso 5: Paso Seguro a Producción (cuando Staging esté 100% aprobado)

1. En tu Google Sheet **real (Producción)** → **Extensiones → Apps Script** → agrega el mismo archivo **`Api.gs`**.
2. Ejecuta **`configurarApiSoloLectura()`** (esto activa `API_READ_ONLY = true` para proteger tus datos).
3. Crea una **Nueva implementación** (o actualiza la implementación existente) y copia la URL `/exec` y el `API_TOKEN` de Producción.
4. Conecta la App Android a Producción y valida que todos los KPIs, meses, bancos y personas coincidan **peso a peso** con tu Dashboard web.
5. Solo cuando estés 100% conforme, ejecuta **`habilitarEscrituraApi()`** en el editor de Apps Script de Producción.
6. *(Reversible en 1 segundo: si alguna vez quieres congelar escritura, vuelve a ejecutar `configurarApiSoloLectura()` o borra `Api.gs`.)*
