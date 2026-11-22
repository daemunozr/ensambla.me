# Pantallazos del Manual de Usuario

Cada figura de `manual.md` usa un PNG de `entregables/manual/img/` con el nombre de la tabla de abajo.
Todos se toman solos con `capturar.py`, salvo el de la terminal (`01-docker.png`), que se toma a mano.
Después de cambiar una captura se vuelve a correr `./generar.sh`.

## Pantallazo a mano: `01-docker.png`

1. En la raíz del proyecto, ejecutar `docker compose up -d --build` y esperar a que termine.
2. Ejecutar `docker compose ps`.
3. Capturar la terminal con la salida de ambos comandos: deben verse los tres servicios (`mariadb`,
   `backend` y `frontend`) con el estado `healthy`.
4. Guardar la captura como `img/01-docker.png` y, en `manual.md`, reemplazar el recuadro «Pantallazo
   pendiente» de la Figura 1 por `![](img/01-docker.png){width=85%}`.

## Capturas automáticas

`capturar.py` recorre la tienda con Playwright (Chromium sin ventana): sin sesión, como cliente, como
administrador, como administrador logístico y en un teléfono. Usa una ventana de 1440 × 900 y, para la
vista móvil, de 390 × 844. En la Figura 9 agrega los marcadores numerados.

El recorrido cambia los datos (registra una cuenta, hace una compra y deja un producto en stock crítico)
y cuenta con los datos de ejemplo, así que debe correr sobre una base recién creada:

```
docker compose down -v && docker compose up -d --build   # en la raíz: base nueva con los datos de ejemplo
python3 -m venv /tmp/pw && /tmp/pw/bin/pip install playwright
/tmp/pw/bin/python -m playwright install chromium
/tmp/pw/bin/python capturar.py                            # en esta carpeta
```

Sin Docker sirven la API con H2 en memoria y `npm run dev`, como en las pruebas de extremo a extremo
(README, sección 10): sus direcciones se indican con `--tienda` (por ejemplo `http://localhost:5173`) y
`--swagger`.

## Lista

| Archivo | Figura | Muestra |
|---|---:|---|
| `01-docker.png` | 1 | Levantar el sistema con Docker Compose (**a mano, pendiente**) |
| `02-tienda.png` | 2 | La tienda recién instalada |
| `03-swagger.png` | 3 | Documentación de la API en Swagger UI |
| `04-registro-errores.png` | 4 | Formulario de registro con los campos obligatorios sin completar |
| `05-registro.png` | 5 | Formulario de registro completo |
| `06-registro-listo.png` | 6 | Cuenta creada |
| `07-login.png` | 7 | Inicio de sesión |
| `08-login-error.png` | 8 | Correo o contraseña incorrectos |
| `09-interfaz-inicial.png` | 9 | Partes de la pantalla principal, con marcadores |
| `10-catalogo.png` | 10 | Catálogo de productos |
| `11-busqueda.png` | 11 | Búsqueda por texto |
| `12-filtros.png` | 12 | Filtro de ofertas ordenado por mayor descuento |
| `13-producto.png` | 13 | Ficha de un producto |
| `14-categorias.png` | 14 | Productos por categoría |
| `15-ofertas.png` | 15 | Ofertas |
| `16-armado-modo.png` | 16 | Elección del modo de armado |
| `17-armado-paso.png` | 17 | Un paso del asistente |
| `18-armado-resumen.png` | 18 | Resumen del armado |
| `19-carrito.png` | 19 | Carrito con un armado y un producto suelto |
| `20-checkout.png` | 20 | Formulario de pago (página completa) |
| `21-pago-error.png` | 21 | Pago rechazado |
| `22-pago-correcto.png` | 22 | Pago aprobado y boleta (página completa) |
| `23-mis-compras.png` | 23 | Historial de compras |
| `24-mi-compra.png` | 24 | Detalle de una compra |
| `25-perfil.png` | 25 | Mi perfil |
| `26-blogs.png` | 26 | Blogs |
| `27-contacto.png` | 27 | Formulario de contacto |
| `28-admin-resumen.png` | 28 | Resumen del panel |
| `29-admin-productos.png` | 29 | Listado de productos |
| `30-admin-eliminar.png` | 30 | Confirmación antes de eliminar |
| `31-admin-producto-editar.png` | 31 | Edición de un producto |
| `32-admin-criticos.png` | 32 | Productos críticos |
| `33-admin-categorias.png` | 33 | Categorías |
| `34-admin-usuarios.png` | 34 | Listado de usuarios |
| `35-admin-usuario.png` | 35 | Ficha de un usuario |
| `36-admin-usuario-nuevo.png` | 36 | Creación de un usuario |
| `37-admin-ordenes.png` | 37 | Listado de órdenes |
| `38-admin-orden.png` | 38 | Detalle de una orden |
| `39-admin-reportes.png` | 39 | Reportes de ventas e inventario |
| `40-logistica-productos.png` | 40 | Panel del administrador logístico |
| `41-acceso-denegado.png` | 41 | Acceso denegado |
| `42-movil-inicio.png` | 42 | La tienda en un teléfono |
| `43-movil-menu.png` | 43 | Menú desplegado en un teléfono |
