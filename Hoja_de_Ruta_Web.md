# Hoja de Ruta: Migración Sistema Seguimiento TC a Web App (Apps Script)

## 1. Arquitectura de Datos (Base de Datos en Google Sheets)
El motor de base de datos seguirá siendo **Google Sheets**, pero lo optimizaremos para que actúe exclusivamente como el "Backend de Datos" de la nueva aplicación web. Ya no necesitaremos hojas puente como `SBase_compras` o `Balance`. Solo usaremos dos hojas maestras:

### Hoja 1: `Compras` (Registro Maestro)
Almacena la transacción original (la cabecera).
- **Columnas clave:** `ID` (Generado automáticamente, ej. UUID), `Fecha Compra`, `Ubicación`, `Nombre Transacción`, `Monto Total`, `Cuotas Totales`, `Monto Cuota`, `Tipo`, `Banco`, `Comprador`, `Meses Gracia`, `Categoría`.

### Hoja 2: `Cuotas_Pagos` (Control de Pagos)
Reemplaza `Balance` y `Base_pagos`. Cada fila es una cuota individual atada al ID de la compra maestra.
- **Columnas clave:** `ID Cuota`, `ID Compra`, `Número de Cuota`, `Monto`, `Fecha Vencimiento Estimada`, `Estado` (PENDIENTE, PAGADO, AVISADO), `Fecha Real de Pago`.

---

## 2. Lógica de Backend (Google Apps Script - `Code.gs`)
El entorno de ejecución será Google Apps Script. El archivo `Code.gs` será el "cerebro" (Backend) que reciba peticiones desde la interfaz web.

- **Servidor Web:** Usará `doGet(e)` con `HtmlService` para servir el `Index.html` (y se añadirá el meta tag viewport para correcto funcionamiento móvil).
- **El Nuevo "Generador de Cuotas":** 
  Se creará una función `registrarCompra(datos)`. Cuando la web envíe el formulario, esta función hará lo siguiente en milisegundos:
  1. Escribe la fila general en la hoja `Compras`.
  2. Ejecuta un bucle iterativo (de 1 hasta el N° de cuotas).
  3. Calcula matemáticamente las fechas de vencimiento sumando el mes base + `Meses Gracia` + N° de iteración.
  4. Hace un guardado masivo (Batch insert) de todas las cuotas generadas directamente en la hoja `Cuotas_Pagos`.

---

## 3. Arquitectura del Frontend (HTML/JS/CSS)
La interfaz vivirá en `Index.html` y se renderizará como una Single Page Application (SPA). Se utilizarán tecnologías estándar (Vanilla JS, CSS nativo) o librerías vía CDN para mantener la ligereza.

### Pantalla 1: Formulario de Nueva Compra
- Un formulario limpio y **responsivo** (adaptado para celular).
- **Previsualizador Automático:** Al ingresar el "Monto", las "Cuotas" y los "Meses de Gracia", una pequeña tabla mostrará en vivo cómo quedará el plan de pagos (fechas e importes) *antes* de enviarlo al servidor.

### Pantalla 2: Panel de Gestión (CRUD de Cuotas)
- Una tabla interactiva alimentada por los datos de `Cuotas_Pagos`.
- **Filtros rápidos:** Ver solo "Pendientes", filtrar por "Comprador" o por "Banco".
- **Botones de Acción:** Cambiar el estado de una cuota a "PAGADO" con un solo clic, sin tener que abrir el Google Sheet. La web se comunicará con `Code.gs` (mediante `google.script.run`) para actualizar la celda exacta en tiempo real.

### Pantalla 3: Dashboard Analítico (El reemplazo de Looker Studio)
Para dejar de depender de Looker Studio, la propia aplicación web incluirá una pestaña "Dashboard".
- **Librería de Gráficos:** Usaremos **Chart.js** (vía CDN) para generar gráficos dinámicos, hermosos y responsivos directamente en el navegador.
- **Métricas a programar:**
  - *Tarjetas (KPIs):* Total Deuda Vigente, Total a Pagar este Mes.
  - *Gráficos de Barras:* Proyección de pagos por mes futuro.
  - *Gráficos Circulares:* Deuda segmentada por Banco y por Comprador.

---

## 4. Fases del Proyecto (Plan de Acción)
1. **Modelado de Hojas:** Limpiar y adaptar un nuevo archivo Google Sheets con las dos hojas estructurales (`Compras` y `Cuotas_Pagos`).
2. **Setup del Proyecto Apps Script:** Crear `Code.gs` con la lógica de escritura/lectura y el generador de cuotas dinámico.
3. **Construcción de la Interfaz (Formulario + Tabla):** Programar el `Index.html` con diseño responsivo, conectándolo al backend con `google.script.run`.
4. **Desarrollo del Dashboard (Chart.js):** Extraer la información consolidada desde el servidor y dibujar los gráficos analíticos, igualando la experiencia de Looker Studio.
