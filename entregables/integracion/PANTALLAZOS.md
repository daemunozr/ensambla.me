# Pantallazos del Documento APIs e Integración

La sección 7.3 de `integracion.md` usa cada una de estas capturas como una figura. Cada archivo va en
`entregables/integracion/img/` con el nombre exacto de la lista, en PNG. Si se toma una de nuevo, se guarda con
el mismo nombre y se vuelve a correr `./generar.sh`; si cambia lo que muestra, también hay que ajustar el
rótulo de su figura en `integracion.md`.

## Preparación

1. Levantar el sistema con Docker, en este orden (README, sección 11.2):
   `docker compose up -d` en `database/`, y `docker compose up -d --build` en `backend/` y en `frontend/`.
2. Abrir Chrome en `http://localhost:8081`.
3. Abrir las herramientas de desarrollo (F12) en la pestaña **Red** (Network), con el filtro
   **Fetch/XHR** y la opción **Conservar registro** (Preserve log) activada.
4. En cada captura deben verse **la interfaz y el panel de Red**, con la petición indicada seleccionada.
   En la petición, la sub-pestaña **Encabezados** (Headers) muestra la URL y el código de estado; la de
   **Vista previa** (Preview) o **Respuesta** (Response), el JSON.

Cuentas: administrador `admin@duoc.cl` / `admin1234`, logística `bodega@duoc.cl` / `bodega123` y cliente
`camila@gmail.com` / `cliente123`.

## Capturas

| Archivo | Cuenta | Pasos | Qué debe verse |
|---|---|---|---|
| `01-swagger.png` | Ninguna | Abrir `http://localhost:8080/swagger-ui.html` | Los seis grupos (Autenticacion, Boletas, Categorias, Comunas, Productos y Usuarios) con sus endpoints. No hace falta el panel de Red |
| `02-catalogo.png` | Ninguna | Recargar la tienda en `/productos` | El catálogo y, en Red, `productos` con estado 200 (Vista previa con la lista) |
| `03-login.png` | Cliente | «Iniciar sesión» con la cuenta de Camila | En Red, `login` con 200 y la respuesta con `accessToken` y `refreshToken`; debajo, la petición `me` |
| `04-login-error.png` | Ninguna | Cerrar sesión e iniciar con `camila@gmail.com` y una contraseña incorrecta | El aviso «Correo o contrasena incorrectos.» y, en Red, `login` con 401 |
| `05-crear-producto.png` | Administrador | Panel › Productos › «Nuevo producto»: SKU `DEMO-001`, nombre, precio `19990`, stock `5`, categoría «Procesadores (CPU)» › «Guardar producto» | El listado con el aviso de producto guardado y, en Red, `productos` (POST) con 201 |
| `06-compra.png` | Cliente | Agregar un producto al carrito › Checkout › pagar con la tarjeta `4242 4242 4242 4242` | La boleta en pantalla y, en Red, `boletas` (POST) con 201 y la respuesta con `numero` y `total` |
| `07-sin-stock.png` | Cliente y administrador | Ver los pasos de abajo | El mensaje «Sin stock suficiente…» en el checkout y, en Red, `boletas` (POST) con 409 |
| `08-mis-compras.png` | Cliente | Abrir «Mis compras» después de recargar la página | Solo las boletas de Camila y, en Red, `boletas` (GET) con 200 |
| `09-logistica.png` | Logística | Panel › Productos | El texto «Vista de solo lectura.», sin botones Editar ni Eliminar |
| `10-eliminar-409.png` | Administrador | Panel › Productos › «Eliminar» en `SSD-NVME-1TB` › confirmar | El mensaje del servidor («No se puede eliminar el producto SSD-NVME-1TB: figura en boletas.») y, en Red, `SSD-NVME-1TB` (DELETE) con 409 |
| `11-mariadb.png` | — | Después de la compra de `06`, en una terminal (ver abajo) | La boleta nueva en `boletas` y sus líneas en `detalles_boleta` |

### Sin stock (`07-sin-stock.png`)

El carrito no deja pedir más unidades que el stock, así que el stock se baja mientras la compra está en
curso. `sessionStorage` es propio de cada pestaña, así que cada pestaña tiene su propia sesión:

1. Pestaña A, como Camila: agregar **2** unidades de un producto al carrito e ir al checkout.
2. Pestaña B (nueva, escribiendo la URL), como administrador: editar ese producto y dejar su stock en **1**.
3. Volver a la pestaña A y pagar con `4242 4242 4242 4242`.

### MariaDB (`11-mariadb.png`)

```
cd database
docker compose exec mariadb mariadb -u ensamblame -pensamblame_dev ensamblame \
  -e "SELECT numero, usuario_run, fecha, entrega, costo_envio FROM boletas ORDER BY numero;
      SELECT * FROM detalles_boleta ORDER BY boleta_numero;"
```

Si se cambiaron las credenciales en `database/.env`, se usan esas.
