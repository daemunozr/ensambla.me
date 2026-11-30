---
title: "Manual de Usuario"
subtitle: "Ensambla.me: tienda de componentes de PC con asistente de armado"
lang: es-CL
---

**Nombre del Proyecto:** Ensambla.me

**Título:** Manual de usuario de la tienda y del panel de administración

**Versión del Documento:** 1.1

**Fecha de Creación:** 22/11/2026

**Última actualización:** 29/11/2026

**Autor:** Daniel Muñoz

**Asignatura:** DSY1104 Desarrollo Fullstack II · Evaluación Parcial 3 · Duoc UC

```{=openxml}
<w:p><w:r><w:br w:type="page"/></w:r></w:p>
```

<!-- Indice: un campo TOC que Word actualiza al abrir el archivo y generar.sh al exportar el PDF.
     Va aqui, y no con --toc, para que quede despues de los datos de la portada. -->

```{=openxml}
<w:sdt><w:sdtPr><w:docPartObj><w:docPartGallery w:val="Table of Contents"/><w:docPartUnique/></w:docPartObj></w:sdtPr><w:sdtContent><w:p><w:pPr><w:pStyle w:val="TOCHeading"/></w:pPr><w:r><w:t xml:space="preserve">Contenido</w:t></w:r></w:p><w:p><w:r><w:fldChar w:fldCharType="begin" w:dirty="true"/><w:instrText xml:space="preserve">TOC \o "1-2" \h \z \u</w:instrText><w:fldChar w:fldCharType="separate"/><w:fldChar w:fldCharType="end"/></w:r></w:p></w:sdtContent></w:sdt>
<w:p><w:r><w:br w:type="page"/></w:r></w:p>
```

# 1. Introducción

## 1.1 Propósito del documento

Este manual explica cómo instalar Ensambla.me y cómo usar cada una de sus funciones. Está dirigido a tres
tipos de lectores: a quien instala el sistema (sección 3), a los clientes que compran en la tienda
(secciones 4 y 5.1) y al personal que la administra: el administrador (sección 5.2) y el administrador
logístico (sección 5.3).

## 1.2 Descripción del sistema

Ensambla.me es una tienda online de componentes de PC. Un cliente recorre el catálogo, busca y filtra
productos, arma un equipo con un asistente que le ofrece solo componentes compatibles con lo que ya eligió,
paga con una pasarela simulada y consulta sus boletas. El personal mantiene productos, categorías y
usuarios desde un panel de administración, consulta las órdenes y revisa reportes de ventas e inventario.

El sistema tiene tres partes, cada una en su propio contenedor Docker: la tienda (una aplicación web hecha
con React), la API REST (Spring Boot), que aplica las reglas de negocio y controla quién puede hacer qué, y
la base de datos MariaDB, donde se guardan productos, categorías, usuarios y boletas.

Cada cuenta tiene uno de tres roles, que define lo que puede ver y hacer:

| Rol | Qué puede hacer |
|---|---|
| Cliente | Comprar, con o sin sesión; gestionar su perfil y consultar su historial de compras. |
| Administrador | Todo lo anterior y el panel completo: productos, categorías, usuarios, órdenes y reportes. |
| Administrador logístico | Consultar productos, productos críticos y órdenes, sin modificarlos, y editar su propio perfil. |

## 1.3 Cómo usar este manual

- Si vas a **instalar** el sistema, sigue la sección 3 en orden.
- Si es tu **primera vez** en la tienda, lee la sección 4: crear una cuenta, iniciar sesión y reconocer
  las partes de la pantalla.
- Para una **tarea concreta**, busca su función en la sección 5, ordenada por rol. Las funciones del
  cliente también sirven al administrador, que puede comprar como cualquier cliente.
- La sección 5.5 reúne los **mensajes** que puede mostrar el sistema y qué hacer ante cada uno.

Cada figura lleva su número y su título, la imagen y una nota con los detalles y la ruta de la pantalla.
Los nombres de botones y campos se escriben entre comillas angulares, tal como aparecen en pantalla (por
ejemplo, «Iniciar sesion»). Las rutas, como `/productos`, se escriben a continuación de la dirección de
la tienda: con la instalación de la sección 3, `http://localhost:8081/productos`.

# 2. Requisitos del sistema

## 2.1 Hardware necesario

- Un computador con Windows 10 u 11, macOS o Linux, capaz de ejecutar Docker.
- Se recomiendan 8 GB de memoria RAM y unos 5 GB libres en disco para las imágenes de Docker.
- Conexión a internet solo durante la instalación, para descargar las imágenes.
- Para usar la tienda basta cualquier computador, tablet o teléfono con un navegador actual: el diseño se
  adapta al tamaño de la pantalla (sección 5.4).

## 2.2 Software necesario

| Software | Para qué | Versión |
|---|---|---|
| Docker y Docker Compose | Construir y ejecutar las tres partes del sistema | Docker Desktop actual (Windows y macOS) o Docker Engine con el complemento Compose (Linux) |
| Navegador web | Usar la tienda y el panel | Chrome, Firefox o Edge en su versión actual |
| Git (opcional) | Descargar el proyecto desde GitHub | Cualquier versión actual; también se puede descargar el `.zip` |

No hace falta instalar Java, Maven ni Node.js: las imágenes de Docker los incluyen. Solo se necesitan para
desarrollar sin Docker, como explica el README del repositorio (secciones 1 y 11).

# 3. Instalación y configuración

## 3.1 Instrucciones de instalación paso a paso

1. **Obtener el proyecto.** Clona el repositorio con
   `git clone https://github.com/daemunozr/ensambla.me.git`, o descomprime el `.zip` entregado, y abre una
   terminal en la carpeta del proyecto.
2. **Construir y levantar el sistema.** En la raíz del proyecto ejecuta:

   ```
   docker compose up -d --build
   ```

   La primera vez tarda varios minutos, porque descarga las imágenes y compila la API y la tienda. Las
   siguientes veces arranca en segundos.
3. **Comprobar que todo esté en marcha.** Ejecuta `docker compose ps`: los tres servicios (`mariadb`,
   `backend` y `frontend`) deben aparecer como `healthy` (Figura 1). La API espera a que la base esté lista
   y la tienda espera a la API, así que el orden de arranque es automático.

**Figura 1**

*Levantar el sistema con Docker Compose*

> **Pantallazo pendiente: `img/01-docker.png`.** Terminal con `docker compose up -d --build` terminado y
> `docker compose ps` con los tres servicios en estado `healthy`.

*Nota: los tres contenedores quedan en segundo plano. Se detienen con `docker compose down`. Es un entorno de
pruebas: al detenerse, la API elimina las tablas y en cada arranque las crea de nuevo con los datos de ejemplo, así
que las cuentas y compras que hagas no se conservan; `docker compose down -v` además borra el volumen de la base.*

4. **Abrir la tienda.** En el navegador, entra a `http://localhost:8081` (Figura 2).

**Figura 2**

*La tienda recién instalada*

![](img/02-tienda.png){width=85%}

*Nota: si en vez de la tienda aparece «No pudimos cargar la tienda», la API todavía está arrancando:
espera unos segundos y pulsa «Reintentar». Ruta `/`.*

5. **(Opcional) Revisar la API.** La documentación interactiva de la API está en
   `http://localhost:8080/swagger-ui.html` (Figura 3). Sirve para probar cada endpoint, pero no hace falta
   para usar la tienda.

**Figura 3**

*Documentación de la API en Swagger UI*

![](img/03-swagger.png){width=85%}

*Nota: la captura muestra el comienzo de la lista, que tiene 25 endpoints agrupados en Autenticación, Boletas,
Categorías, Comunas, Productos y Usuarios. Para probar uno privado se inicia sesión con `POST /api/v1/auth/login` y
se pega el token en «Authorize».*

## 3.2 Configuración inicial

**Datos de ejemplo.** En cada arranque, la API crea las tablas y carga 9 categorías, 9 productos, 3 boletas y estas
cuentas, una por rol:

| Rol | Correo | Contraseña |
|---|---|---|
| Administrador | `admin@duoc.cl` | `admin1234` |
| Administrador logístico | `bodega@duoc.cl` | `bodega123` |
| Cliente | `camila@gmail.com` | `cliente123` |

**Puertos y claves.** La configuración por defecto sirve para usar el sistema en el mismo computador. Para
cambiar algo, copia el archivo `.env.example` de la raíz como `.env`, edita el valor y vuelve a ejecutar
`docker compose up -d --build`:

| Variable | Por defecto | Para qué |
|---|---|---|
| `WEB_PORT` | `8081` | Puerto de la tienda |
| `API_PORT` | `8080` | Puerto de la API; si cambia, también `VITE_API_URL` |
| `DB_PORT` | `3307` | Puerto de MariaDB en el computador |
| `JWT_SECRET` | Clave de desarrollo | Firma de los tokens de sesión. **Debe cambiarse** si el sistema se publica |
| `VITE_API_URL` | `http://localhost:8080/api/v1` | Dirección de la API tal como la ve el navegador |

Cada parte también se puede levantar por separado, desde su carpeta (`database/`, `backend/` y
`frontend/`), con su propio `docker-compose.yml`. Se usa uno de los dos modos, no ambos a la vez, porque
publican los mismos puertos.

# 4. Comenzando

## 4.1 Crear una cuenta

Comprar no exige una cuenta, pero con ella los datos de envío se completan solos y se puede consultar el
historial de compras. Para crearla, pulsa «Registrarse» en la barra superior.

**Figura 4**

*Formulario de registro con los campos obligatorios sin completar*

![](img/04-registro-errores.png){width=85%}

*Nota: el formulario no se envía mientras falte un dato o haya uno inválido; cada campo con problemas se
marca en rojo con su mensaje. Ruta `/registro`.*

Completa los datos:

- **RUN:** sin puntos ni guion y con el dígito verificador, por ejemplo `190110222`.
- **Nombre** (hasta 50 caracteres) y **Apellidos** (hasta 100).
- **Correo:** solo se aceptan los dominios `@duoc.cl`, `@profesor.duoc.cl` y `@gmail.com`.
- **Contraseña:** de 4 a 10 caracteres.
- **Fecha de nacimiento:** opcional.
- **Comuna** y **Dirección:** la comuna se elige de la lista (están todas, ordenadas por nombre); no se pide región.

**Figura 5**

*Formulario de registro completo*

![](img/05-registro.png){width=85%}

*Nota: cada campo válido se marca en verde y muestra debajo una ayuda con el formato esperado.*

Pulsa «Crear mi cuenta». La cuenta se crea siempre con el rol Cliente.

**Figura 6**

*Cuenta creada*

![](img/06-registro-listo.png){width=85%}

*Nota: el mensaje confirma el nombre y el correo de la cuenta y enlaza al inicio de sesión. Si el RUN o el
correo ya están registrados, el mensaje lo indica y la cuenta no se crea.*

## 4.2 Iniciar sesión

Pulsa «Iniciar sesion» en la barra superior, escribe tu correo y tu contraseña y pulsa «Entrar».

**Figura 7**

*Inicio de sesión*

![](img/07-login.png){width=85%}

*Nota: a la derecha están las cuentas de ejemplo de cada rol. Ruta `/login`.*

Al entrar, cada rol llega a su propia vista: el cliente a la tienda, el administrador al resumen del panel
y el administrador logístico a la lista de productos del panel. Si llegaste al inicio de sesión desde una
página que lo exigía, vuelves a esa página.

**Figura 8**

*Correo o contraseña incorrectos*

![](img/08-login-error.png){width=85%}

*Nota: el mensaje es el mismo si falla el correo o la contraseña, para no revelar qué cuentas existen.*

La sesión se mantiene al recargar la página y termina al pulsar «Cerrar sesion» o al cerrar la pestaña.
Mientras está abierta, el sistema la renueva solo, sin volver a pedir la contraseña. «Cerrar sesion» también la
cierra en el servidor: los datos de acceso que quedaban en el navegador dejan de servir. El carrito no depende de la
sesión: se conserva en el navegador aunque la cierres.

## 4.3 Interfaz de usuario inicial

La Figura 9 muestra la página de inicio con la sesión de un cliente abierta. Los números marcan sus
partes:

**Figura 9**

*Partes de la pantalla principal*

![](img/09-interfaz-inicial.png){width=100%}

*Nota: los marcadores numerados se agregaron para este manual. Ruta `/`.*

1. **Barra de sesión:** el saludo con tu nombre y rol, y los enlaces a «Mi perfil», «Mis compras» y, para
   el personal, «Panel de administracion». Sin sesión muestra «Iniciar sesion» y «Registrarse».
2. **Logo:** vuelve al inicio desde cualquier página.
3. **Menú principal:** Inicio, Productos, Categorías, Ofertas, Armar mi PC, Blogs, Nosotros y Contacto.
4. **Buscador:** busca por nombre, código o descripción y lleva al catálogo con los resultados.
5. **Carrito:** el número rojo indica cuántas unidades tiene.
6. **Barra de categorías:** lleva al catálogo filtrado por la categoría elegida; debajo, un acceso al
   asistente de armado.
7. **Contenido de la página:** en el inicio, la presentación del asistente y los productos destacados.

Al final de cada página hay un pie con los enlaces principales y los datos de contacto de la tienda.

# 5. Uso del software

## 5.1 Funciones del cliente

### Ver el catálogo

«Productos» muestra todo el catálogo. Cada tarjeta tiene la imagen, la categoría, el nombre y el precio;
si el producto está en oferta, el precio rebajado, el de lista tachado y el porcentaje de descuento.

**Figura 10**

*Catálogo de productos*

![](img/10-catalogo.png){width=85%}

*Nota: el botón de cada tarjeta agrega el producto al carrito; si no queda stock, dice «Sin stock» y no se
puede pulsar. Ruta `/productos`.*

### Buscar y filtrar

Sobre el catálogo hay un buscador y filtros por categoría, precio mínimo y máximo, solo ofertas y solo con
stock, además del orden (catálogo, precio, nombre o mayor descuento). El texto y los precios se aplican al
pulsar «Aplicar»; el resto, al cambiarlos. «Limpiar filtros» los quita todos.

**Figura 11**

*Búsqueda por texto*

![](img/11-busqueda.png){width=85%}

*Nota: la búsqueda no distingue mayúsculas ni tildes. Ruta `/productos?q=ryzen`.*

**Figura 12**

*Filtro de ofertas ordenado por mayor descuento*

![](img/12-filtros.png){width=85%}

*Nota: los filtros quedan en la dirección de la página, así que el enlace se puede compartir y el botón
Atrás del navegador los recupera. Ruta `/productos?oferta=1&orden=descuento`.*

### Ver un producto

Al pulsar el nombre de un producto se abre su ficha, con la descripción, el código, la categoría y el
stock disponible.

**Figura 13**

*Ficha de un producto*

![](img/13-producto.png){width=85%}

*Nota: «Anadir al carrito» suma una unidad; no deja agregar más unidades que las que hay en stock. Ruta
`/productos/CPU-R5-7600`.*

### Categorías y ofertas

«Categorias» agrupa los productos de cada categoría; «Ofertas» muestra solo los productos con descuento,
del mayor al menor, con los mismos filtros del catálogo.

**Figura 14**

*Productos por categoría*

![](img/14-categorias.png){width=85%}

*Nota: cada grupo muestra hasta tres productos y un enlace para ver el resto. Ruta `/categorias`.*

**Figura 15**

*Ofertas*

![](img/15-ofertas.png){width=85%}

*Nota: el precio en oferta es el que se cobra en el carrito y en la boleta. Ruta `/ofertas`.*

### Armar un PC con el asistente

«Armar mi PC» guía la elección de componentes, una categoría a la vez: procesador, placa madre, memoria
RAM, almacenamiento, fuente de poder, gabinete, refrigeración, tarjeta gráfica y periféricos. En cada paso
solo se ofrecen los componentes compatibles con el elegido en el paso anterior.

1. Elige el modo: «Armar equipo completo» recorre las nueve categorías; «Armar por modulos» permite omitir
   categorías y terminar cuando quieras.

**Figura 16**

*Elección del modo de armado*

![](img/16-armado-modo.png){width=85%}

*Nota: ruta `/armado`.*

2. En cada paso marca un componente y pulsa «Continuar». «Volver» regresa al paso anterior; en el modo por
   módulos, «Omitir esta categoria» la salta y «Finalizar aqui» termina con lo ya elegido.

**Figura 17**

*Un paso del asistente*

![](img/17-armado-paso.png){width=85%}

*Nota: arriba, el avance por categorías; bajo el título, el componente que filtra las opciones (aquí, el
procesador elegido en el paso 1). Un componente sin stock aparece pero no se puede elegir.*

3. Revisa el resumen y pulsa «Agregar el armado al carrito».

**Figura 18**

*Resumen del armado*

![](img/18-armado-resumen.png){width=85%}

*Nota: el precio del conjunto es la suma de sus componentes, con las ofertas aplicadas.*

### Revisar el carrito

El carrito muestra cada armado como un grupo con sus componentes y, aparte, los productos sueltos. Se
puede cambiar la cantidad de cada línea, eliminar una línea o quitar un armado completo.

**Figura 19**

*Carrito con un armado y un producto suelto*

![](img/19-carrito.png){width=85%}

*Nota: la cantidad va de 1 al stock disponible. El costo de envío se calcula al pagar. Ruta `/carrito`.*

### Pagar la compra

Pulsa «Ir a pagar». Con la sesión iniciada, los datos de envío ya vienen completos; sin sesión, se
escriben a mano.

1. Revisa o completa nombre, apellidos, correo, comuna y dirección.
2. Elige la entrega: despacho a domicilio ($4.990, gratis desde $200.000 en productos) o retiro en tienda
   (gratis).
3. Escribe los datos de la tarjeta. El pago es **simulado**: no se cobra nada y la tarjeta no se guarda.
   Las tarjetas de prueba son `4242 4242 4242 4242` (aprueba), `4000 0000 0000 0002` (la rechaza el
   emisor) y `4000 0000 0000 9995` (fondos insuficientes), con cualquier vencimiento futuro y un código de
   3 o 4 dígitos.
4. Pulsa «Pagar».

**Figura 20**

*Formulario de pago*

![](img/20-checkout.png){width=62%}

*Nota: a la derecha, el resumen del pedido con el envío y el total. Antes de cobrar se revisa el stock de
cada producto. Ruta `/checkout`.*

Si la tarjeta es rechazada, no se cobra nada y el carrito no cambia. «Reintentar el pago» vuelve al
formulario con los datos de envío ya escritos.

**Figura 21**

*Pago rechazado*

![](img/21-pago-error.png){width=85%}

*Nota: el mensaje indica el motivo del rechazo. Ruta `/pago/error`.*

Si el pago se aprueba, la compra queda registrada con un número `ORD-AAAA-NNNN`, el carrito se vacía y se
muestra la boleta.

**Figura 22**

*Pago aprobado y boleta*

![](img/22-pago-correcto.png){width=85%}

*Nota: la boleta detalla el comprador, la entrega, cada producto con su precio y el total con el IVA
desglosado (neto más 19 %). «Imprimir boleta» abre la impresión del navegador. Quien compra sin sesión
debe guardar su boleta en este momento, porque después no puede volver a consultarla. Ruta
`/pago/correcto/ORD-2026-0004`.*

### Consultar mis compras

«Mis compras», en la barra superior, lista las compras de la cuenta de la más reciente a la más antigua,
con la cantidad de compras y el gasto total. «Ver boleta» abre el detalle.

**Figura 23**

*Historial de compras*

![](img/23-mis-compras.png){width=85%}

*Nota: disponible para clientes y administradores. Ruta `/mis-compras`.*

**Figura 24**

*Detalle de una compra*

![](img/24-mi-compra.png){width=85%}

*Nota: solo se ve una boleta propia; la de otra cuenta aparece como «Orden no encontrada». Ruta
`/mis-compras/ORD-2026-0004`.*

### Editar mi perfil

«Mi perfil» permite cambiar los datos personales y de despacho (el RUN y el tipo de cuenta no se editan)
y, en el recuadro de la derecha, la contraseña: se pide la actual, la nueva y su repetición.

**Figura 25**

*Mi perfil*

![](img/25-perfil.png){width=85%}

*Nota: «Guardar mis datos» actualiza también el saludo de la barra superior. La contraseña nueva debe ser
distinta de la actual. Ruta `/perfil`.*

### Blogs y contacto

«Blogs» reúne artículos sobre armado de equipos; «Contacto» tiene un formulario para enviar una consulta a
la tienda.

**Figura 26**

*Blogs*

![](img/26-blogs.png){width=85%}

*Nota: «Leer el articulo» abre el texto completo. Ruta `/blogs`.*

**Figura 27**

*Formulario de contacto*

![](img/27-contacto.png){width=85%}

*Nota: nombre (hasta 100 caracteres), correo de un dominio permitido y comentario (hasta 500) son
obligatorios. Ruta `/contacto`.*

## 5.2 Funciones del administrador

El administrador entra al panel al iniciar sesión, o desde «Panel de administracion» en la barra
superior. El menú de la izquierda lleva a cada sección y «Volver a la tienda» regresa a la tienda.

### Resumen

**Figura 28**

*Resumen del panel*

![](img/28-admin-resumen.png){width=85%}

*Nota: muestra los productos del catálogo, los que están en stock crítico, los usuarios y las órdenes, con
accesos a cada sección. Ruta `/admin`.*

### Mantenedor de productos

«Productos» lista el catálogo con su precio, stock y umbral crítico; una alerta marca los productos con
poco stock. El buscador filtra por código, nombre o categoría.

**Figura 29**

*Listado de productos*

![](img/29-admin-productos.png){width=85%}

*Nota: «Nuevo producto» abre el formulario vacío; «Editar» y «Eliminar» actúan sobre cada fila. Ruta
`/admin/productos`.*

**Figura 30**

*Confirmación antes de eliminar*

![](img/30-admin-eliminar.png){width=85%}

*Nota: eliminar siempre pide confirmación. Un producto que figura en alguna orden no se puede eliminar: el
sistema lo impide para que la boleta conserve su detalle.*

**Figura 31**

*Edición de un producto*

![](img/31-admin-producto-editar.png){width=85%}

*Nota: el código (SKU) no cambia al editar. El precio admite hasta 2 decimales y 0 (producto gratuito); el
descuento es un entero de 0 a 90 y el formulario muestra el precio final. El «Stock critico» es el umbral
de la alerta de bajo inventario. Ruta `/admin/productos/CASE-ATX-MESH/editar`.*

### Productos críticos

Lista los productos cuyo stock es igual o menor que su umbral crítico: primero los agotados y luego los que
más unidades necesitan.

**Figura 32**

*Productos críticos*

![](img/32-admin-criticos.png){width=85%}

*Nota: en la figura aparece el gabinete, cuyo stock se bajó a 2 en la Figura 31 (su umbral es 3). «Editar»
lleva a la ficha para reponerlo. Ruta `/admin/productos/criticos`.*

### Mantenedor de categorías

**Figura 33**

*Categorías*

![](img/33-admin-categorias.png){width=85%}

*Nota: muestra el paso de cada categoría en el asistente de armado y cuántos productos tiene. El código no
cambia al editar. No se puede eliminar una categoría que tiene productos o que es un paso del asistente; una
categoría nueva aparece en el catálogo, pero no en el asistente. Ruta `/admin/categorias`.*

### Mantenedor de usuarios

**Figura 34**

*Listado de usuarios*

![](img/34-admin-usuarios.png){width=85%}

*Nota: el buscador filtra por RUN, nombre, correo, tipo o comuna. «Ver» abre la ficha del usuario. No se
puede eliminar la propia cuenta ni un usuario con compras. Ruta `/admin/usuarios`.*

**Figura 35**

*Ficha de un usuario*

![](img/35-admin-usuario.png){width=85%}

*Nota: muestra sus datos (nunca la contraseña) y su historial de compras, con enlace a cada boleta. Ruta
`/admin/usuarios/123456785`.*

**Figura 36**

*Creación de un usuario*

![](img/36-admin-usuario-nuevo.png){width=85%}

*Nota: tiene las mismas reglas del registro (sección 4.1) más el «Tipo de usuario», que solo se asigna
aquí. Al editar, la contraseña puede quedar vacía para conservar la actual, y nadie puede cambiar el tipo de
su propia cuenta. Ruta `/admin/usuarios/nuevo`.*

### Órdenes

«Ordenes» lista todas las compras, de la más reciente a la más antigua, con el cliente (o «Invitado»), la
fecha, los productos y el total. El buscador filtra por número, cliente, correo o producto.

**Figura 37**

*Listado de órdenes*

![](img/37-admin-ordenes.png){width=85%}

*Nota: las órdenes son de solo lectura: una compra no se edita ni se elimina. Ruta `/admin/ordenes`.*

**Figura 38**

*Detalle de una orden*

![](img/38-admin-orden.png){width=85%}

*Nota: muestra la misma boleta que recibió el cliente. Ruta `/admin/ordenes/ORD-2026-0004`.*

### Reportes

**Figura 39**

*Reportes de ventas e inventario*

![](img/39-admin-reportes.png){width=85%}

*Nota: el período «Desde» y «Hasta» incluye ambos días; sin fechas abarca todas las órdenes. Resume los
ingresos (con IVA), las órdenes, el ticket promedio y las unidades vendidas, y detalla las ventas por mes y
por categoría, los cinco productos más vendidos, los clientes que más gastan y el inventario valorizado,
con la cantidad de productos en stock crítico. Ruta `/admin/reportes`.*

## 5.3 Funciones del administrador logístico

El administrador logístico (el «Vendedor» del enunciado del curso) solo consulta: ve el listado de
productos y su ficha en la tienda, los productos críticos y las órdenes con su boleta, y edita su propio
perfil. El resto del panel no aparece en su menú.

**Figura 40**

*Panel del administrador logístico*

![](img/40-logistica-productos.png){width=85%}

*Nota: el menú tiene solo Productos, Críticos, Ordenes y Mi perfil, y el listado no tiene botones para
crear, editar ni eliminar. Ruta `/admin/productos`.*

Si abre por su dirección una sección que no le corresponde, la pantalla lo impide:

**Figura 41**

*Acceso denegado*

![](img/41-acceso-denegado.png){width=85%}

*Nota: «Ir a donde si tienes acceso» lo lleva a su vista. Aunque se saltara esta pantalla, la API rechaza
cualquier cambio que su rol no permite. Ruta `/admin/usuarios`.*

## 5.4 Navegación por el software

**Menús.** La barra de sesión (arriba), el menú principal y la barra de categorías están en todas las
páginas de la tienda (sección 4.3). En el panel, el menú de la izquierda muestra solo las secciones del rol
y «Volver a la tienda» regresa a la tienda.

**Direcciones de cada sección.** Todas las secciones tienen su propia dirección, que se puede guardar como
marcador:

| Sección | Ruta | Quién la ve |
|---|---|---|
| Inicio, catálogo, categorías, ofertas | `/`, `/productos`, `/categorias`, `/ofertas` | Todos |
| Asistente de armado y carrito | `/armado`, `/carrito` | Todos |
| Pago | `/checkout` | Todos (no exige sesión) |
| Registro e inicio de sesión | `/registro`, `/login` | Todos |
| Mi perfil | `/perfil` | Cualquier rol con sesión |
| Mis compras | `/mis-compras` | Cliente y Administrador |
| Panel: resumen, categorías, usuarios y reportes | `/admin`, `/admin/categorias`, `/admin/usuarios`, `/admin/reportes` | Administrador |
| Panel: productos, críticos y órdenes | `/admin/productos`, `/admin/productos/criticos`, `/admin/ordenes` | Administrador y Administrador logístico |

Si una página exige sesión y no la hay, el sistema lleva al inicio de sesión y, al entrar, vuelve a esa
página.

**En un teléfono.** El diseño se adapta a pantallas pequeñas: la barra de categorías pasa arriba del
contenido y el menú principal se pliega en el botón de tres líneas, que lo despliega con el buscador y el
carrito.

**Figura 42**

*La tienda en un teléfono*

![](img/42-movil-inicio.png){width=32%}

*Nota: vista con 390 píxeles de ancho. Ruta `/`.*

**Figura 43**

*Menú desplegado en un teléfono*

![](img/43-movil-menu.png){width=32%}

*Nota: al elegir una opción, el menú se pliega solo.*

## 5.5 Mensajes frecuentes

| Mensaje | Qué significa | Qué hacer |
|---|---|---|
| «No pudimos cargar la tienda» | La tienda no logra comunicarse con la API. | Esperar unos segundos y pulsar «Reintentar». Si sigue, revisar con `docker compose ps` que los tres servicios estén en marcha. |
| «Correo o contrasena incorrectos.» | El correo o la contraseña no coinciden. | Revisar los datos; las cuentas de ejemplo están en la sección 3.2. |
| «Tu sesion no es valida o vencio. Inicia sesion de nuevo.» | La sesión expiró y no se pudo renovar (por ejemplo, porque la cuenta se eliminó o porque otra pestaña con la misma sesión ya la renovó: el servidor la cierra por seguridad). | Volver a iniciar sesión. |
| «Acceso denegado» | El rol de la cuenta no tiene permiso para esa sección. | Pulsar «Ir a donde si tienes acceso». |
| «Sin stock suficiente: …» | Mientras se pagaba, otro cliente compró las últimas unidades. | Revisar el carrito, que se ajusta al stock disponible, y volver a pagar. |
| «No se puede eliminar el producto …: figura en boletas.» | El producto está en alguna compra y la boleta necesita su detalle. | Dejarlo con stock 0 si ya no se vende. |
| «No se pudo conectar con el servidor. …» | La API no responde. | Revisar que el sistema esté en marcha (sección 3.1). |
