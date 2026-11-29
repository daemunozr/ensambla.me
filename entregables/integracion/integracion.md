---
title: "Documentación de APIs e Integración"
subtitle: "Ensambla.me: tienda de componentes de PC con asistente de armado"
lang: es-CL
---

**Nombre del Proyecto:** Ensambla.me

**Título:** Documentación de la API REST y de su integración con el frontend

**Versión del Documento:** 1.0

**Fecha de Creación:** 22/11/2026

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

# 1. Descripción general

Este documento describe la API REST de Ensambla.me y cómo el frontend se comunica con ella. Explica el
modelo de la base de datos, cada endpoint con sus datos de entrada, respuestas y permisos, la seguridad
de la comunicación, el flujo de datos entre las dos partes y las pruebas que comprueban que la
comunicación funciona. Está dirigido a desarrolladores que mantengan el sistema y a quienes lo evalúan.

Ensambla.me es una tienda online de componentes de PC. Un cliente recorre el catálogo, arma un equipo
con el asistente guiado por compatibilidad, compra y consulta sus boletas. El administrador mantiene
productos, categorías y usuarios, y el administrador logístico (el «Vendedor» del enunciado) consulta
productos y órdenes.

El sistema tiene tres partes independientes, cada una con su propio `docker-compose.yml`:

| Parte | Tecnología | Carpeta | Dirección por defecto |
|-------------|----------------------------------------|---------------|--------------------------------|
| Base de datos | MariaDB 11.8 | `database/` | `localhost:3307` |
| Backend (API REST) | Java 21, Spring Boot 4.1.2, Spring Data JPA, Spring Security, jjwt 0.12.6 y springdoc-openapi 3.2.0 | `backend/` | `http://localhost:8080` |
| Frontend | React 19, React Router 8 y Vite 8; en Docker se sirve compilado con nginx | `frontend/` | `http://localhost:8081` (Docker) o `http://localhost:5173` (desarrollo) |

# 2. Información general

- **URL base de la API:** `http://localhost:8080/api/v1`
- **URL de la documentación Swagger:** `http://localhost:8080/swagger-ui.html`
- **Especificación OpenAPI 3.1:** `http://localhost:8080/v3/api-docs`
- **Formato:** JSON en UTF-8. Las fechas van como `AAAA-MM-DD` y los montos en pesos chilenos con IVA
  incluido.
- **Autenticación:** token JWT en la cabecera `Authorization: Bearer <token>` (sección 5).

## 2.1 Cómo levantar el sistema

Cada parte se levanta desde su carpeta y en cualquier orden; si la API arranca antes que la base,
reintenta hasta que esté lista.

| Carpeta | Comando | Resultado |
|---------------|----------------------------------------|---------------------------------------------|
| `database/` | `docker compose up -d` | MariaDB en el puerto 3307 |
| `backend/` | `docker compose up -d --build` | API en `http://localhost:8080` y Swagger en `/swagger-ui.html` |
| `frontend/` | `docker compose up -d --build` | Tienda en `http://localhost:8081` |

En cada arranque la API recrea las tablas (`ddl-auto: create-drop`) y la clase `CargaInicial` carga las 78
comunas, 9 categorías, 9 productos, 3 usuarios de ejemplo y 3 boletas. Es un entorno de pruebas: las tablas se
eliminan al detener la API, así que los datos no sobreviven a un reinicio.

## 2.2 Cuentas de ejemplo

| Rol | Correo | Contraseña |
|---------------------------------------------|------------------------------|-------------------------|
| Administrador (`ADMIN`) | `admin@duoc.cl` | `admin1234` |
| Administrador logístico (`LOGISTICA`) | `bodega@duoc.cl` | `bodega123` |
| Cliente (`CLIENTE`) | `camila@gmail.com` | `cliente123` |

## 2.3 Roles

- **ADMIN:** acceso completo: mantenedores de productos, categorías y usuarios, y todas las boletas.
- **LOGISTICA:** el «Vendedor» del enunciado. Lee productos y todas las boletas; no modifica nada.
- **CLIENTE:** compra y consulta solo sus propias boletas.
- **Invitado (sin cuenta):** lee el catálogo y puede comprar; su boleta no queda asociada a una cuenta.

## 2.4 Versionado

Todas las rutas cuelgan de `/api/v1/`. La plantilla del curso muestra dos versiones (v1 y v2) a modo de
ejemplo; Ensambla.me tiene una sola, `v1`. Las rutas sin versión, como `/api/productos`, no existen: sin
token responden 401, porque la seguridad exige sesión en toda ruta no declarada antes de llegar al 404,
y con token responden 404 («No existe la ruta /api/productos.»). Una versión nueva se publicaría en
`/api/v2/` sin romper a los clientes de `v1`.

## 2.5 Formato de los errores

Todos los errores comparten el esquema `ErrorResponse`. El campo `errores` trae el mensaje de cada campo
inválido cuando el error es de validación; en los demás casos es `null`.

```json
{
  "estado": 400,
  "mensaje": "Hay campos invalidos.",
  "errores": { "precio": "El precio no puede ser negativo." },
  "fecha": "2026-11-22T14:41:18.052571552"
}
```

| Código | Cuándo ocurre |
|------------|----------------------------------------------------------------------------------------|
| 400 | Un campo no cumple su validación, el JSON está mal formado o un entero llega con decimales |
| 401 | Falta la sesión, el token es inválido o está vencido, o las credenciales del login son incorrectas |
| 403 | El rol del token no tiene permiso para la ruta |
| 404 | No existe el recurso (producto, categoría, usuario, boleta, comuna) o la ruta |
| 409 | Choca con una regla de negocio: código repetido, sin stock, o se intenta eliminar algo que otros registros usan |
| 500 | Error inesperado del servidor: se registra en el log y el cliente solo recibe «Ocurrio un error en el servidor.» |

# 3. Modelo de base de datos

La base es MariaDB 11.8. Las tablas las crea JPA a partir de las entidades del paquete `model` del
backend, en cada arranque (`ddl-auto: create-drop`). El modelo sigue el que propuso el curso, `USUARIO →
BOLETA → DETALLE_BOLETA ← PRODUCTO ← CATEGORIA`, y suma la tabla `comunas`, a la que apuntan `usuarios` y
`boletas`. En el frontend la boleta se llama «orden» y su detalle «ítem de orden», con los mismos campos.

No hay tabla de regiones ni columna `region`: del despacho se encarga una empresa de logística que ya tiene
esa información en su base de datos, así que el sistema solo necesita guardar la comuna. Por eso `comunas`
tiene únicamente `codigo` (su nombre en minúsculas y con guiones, como `nunoa`) y `nombre`.

![Figura 1. Modelo de datos: tablas, columnas y relaciones que crea JPA en MariaDB.](img/modelo-er.png){width=100%}

| Relación | Cardinalidad | Regla |
|----------------------|----------------|--------------------------------------------------------------|
| `categorias` → `productos` | 1 a N | Todo producto tiene una categoría. Una categoría con productos no se elimina (409). |
| `comunas` → `usuarios` | 1 a N | Todo usuario tiene una comuna (`comuna_codigo`, clave foránea). La base no acepta una comuna que no exista, y la API responde 404. |
| `comunas` → `boletas` | 1 a N | La boleta guarda la comuna de despacho con la misma clave foránea. |
| `usuarios` → `boletas` | 0..1 a N | `usuario_run` es nulo en la compra de un invitado. Un usuario con boletas no se elimina (409). |
| `boletas` → `detalles_boleta` | 1 a 1..N | Una boleta tiene al menos una línea; el detalle se guarda junto con la boleta. |
| `productos` → `detalles_boleta` | 1 a N | Un producto que figura en una boleta no se elimina (409), así la boleta nunca pierde su detalle. |

Reglas que aplica la base junto con el servicio:

- **Compra en una sola transacción.** El servidor valida el stock de todas las líneas, guarda el precio
  vigente de cada producto (con el descuento aplicado), descuenta el stock, calcula el envío y numera la
  boleta. Si algo falla, no cambia nada.
- **Precio congelado.** `precio_unitario` guarda el precio al momento de comprar: si después cambia el
  precio del producto, la boleta no cambia.
- **Envío.** Despacho a domicilio $4.990, gratis desde $200.000; retiro en tienda, gratis.
- **Número de boleta.** `ORD-AAAA-NNNN`, correlativo dentro del año, con la fecha del reloj de la API en
  la zona `America/Santiago`.
- **Valores calculados.** Subtotal, neto, IVA (19 %) y total no se guardan: se calculan al responder.
- **Contraseñas.** Se guardan cifradas con BCrypt y nunca aparecen en una respuesta.

# 4. Documentación de endpoints

Resumen de los 24 endpoints de la versión 1. La columna «Frontend» indica si la tienda lo usa; los que no,
quedan disponibles para Swagger y otros clientes, porque la tienda lee esos datos de la copia que ya
cargó (sección 6).

| Método | Ruta (`/api/v1`) | Descripción | Acceso | Frontend |
|------------|--------------------------|--------------------------------|----------------|--------------|
| POST | `/auth/login` | Inicia sesión | Pública | Sí |
| POST | `/auth/registro` | Registra un cliente | Pública | Sí |
| POST | `/auth/refresh` | Renueva los tokens | Pública | Sí |
| GET | `/categorias` | Lista las categorías | Pública | Sí |
| GET | `/categorias/{codigo}` | Obtiene una categoría | Pública | No |
| POST | `/categorias` | Crea una categoría | ADMIN | Sí |
| PUT | `/categorias/{codigo}` | Edita una categoría | ADMIN | Sí |
| DELETE | `/categorias/{codigo}` | Elimina una categoría | ADMIN | Sí |
| GET | `/productos` | Lista los productos | Pública | Sí |
| GET | `/productos/{sku}` | Obtiene un producto | Pública | No |
| POST | `/productos` | Crea un producto | ADMIN | Sí |
| PUT | `/productos/{sku}` | Edita un producto | ADMIN | Sí |
| DELETE | `/productos/{sku}` | Elimina un producto | ADMIN | Sí |
| GET | `/usuarios` | Lista los usuarios | ADMIN | Sí |
| GET | `/usuarios/{run}` | Obtiene un usuario | ADMIN | No |
| POST | `/usuarios` | Crea un usuario | ADMIN | Sí |
| PUT | `/usuarios/{run}` | Edita un usuario | ADMIN | Sí |
| DELETE | `/usuarios/{run}` | Elimina un usuario | ADMIN | Sí |
| GET | `/usuarios/me` | Cuenta en sesión | Con sesión | Sí |
| PUT | `/usuarios/me` | Edita la cuenta en sesión | Con sesión | Sí |
| GET | `/boletas` | Lista las boletas | Con sesión | Sí |
| GET | `/boletas/{numero}` | Obtiene una boleta | Con sesión | No |
| POST | `/boletas` | Registra una compra | Pública (token opcional) | Sí |
| GET | `/comunas` | Lista las comunas de despacho | Pública | Sí |

## 4.1 Autenticación (`/api/v1/auth`)

#### POST `/api/v1/auth/login`

- **Descripción:** inicia sesión. Valida el correo y la contraseña y entrega un token de acceso (15
  minutos) y uno de renovación (7 días).
- **Método HTTP:** `POST`
- **Datos de entrada:** `{ "correo": "camila@gmail.com", "contrasena": "cliente123" }`
- **Respuesta:** `200` (tokens y datos de la sesión), `400` (falta el correo o la contraseña), `401`
  (correo o contraseña incorrectos).
- **Autenticación:** No (pública).
- **Observaciones:** el error es el mismo si el correo no existe o si la contraseña es incorrecta, para no
  revelar qué cuentas existen. El correo se acepta con mayúsculas y espacios. Respuesta de ejemplo (tokens
  acortados):

```json
{ "accessToken": "eyJhbGciOiJIUzI1NiJ9...", "refreshToken": "eyJhbGciOiJIUzI1NiJ9...",
  "tipo": "Bearer", "expiraEn": 900, "run": "123456785", "nombre": "Camila", "rol": "CLIENTE" }
```

- **Uso en el frontend:** página «Iniciar sesión» (`SesionProvider`). Con el token recibido pide de
  inmediato `GET /usuarios/me` para completar apellidos y correo.

#### POST `/api/v1/auth/registro`

- **Descripción:** registra una cuenta nueva, siempre con rol `CLIENTE`.
- **Método HTTP:** `POST`
- **Datos de entrada:**

```json
{ "run": "187654327", "nombre": "Valentina", "apellidos": "Rojas Soto",
  "correo": "valentina@gmail.com", "contrasena": "clave1234", "fechaNacimiento": "2000-05-14",
  "comuna": "providencia", "direccion": "Av. Providencia 1234, depto 5" }
```

- **Respuesta:** `201` (cuenta creada), `400` (datos inválidos), `404` (no existe la comuna), `409` (el RUN o
  el correo ya están registrados).
- **Autenticación:** No (pública).
- **Observaciones:** el rol no se puede elegir; los demás roles los crea un administrador. Se valida el
  dígito verificador del RUN (módulo 11), el dominio del correo (`duoc.cl`, `profesor.duoc.cl` o
  `gmail.com`) y la contraseña de 4 a 10 caracteres. La comuna es uno de los códigos de `GET /comunas`; no se
  pide región.
- **Uso en el frontend:** página «Registro».

#### POST `/api/v1/auth/refresh`

- **Descripción:** canjea un token de renovación por un token de acceso nuevo y otro de renovación.
- **Método HTTP:** `POST`
- **Datos de entrada:** `{ "refreshToken": "eyJhbGciOiJIUzI1NiJ9..." }`
- **Respuesta:** `200` (tokens nuevos), `400` (falta el token), `401` (token inválido, vencido o que no es
  de renovación).
- **Autenticación:** No (pública).
- **Observaciones:** el rol se vuelve a leer de la base, así un cambio de rol se aplica al renovar. Un token
  de acceso no sirve aquí («El token no es de tipo renovacion.»).
- **Uso en el frontend:** automático. El cliente HTTP lo llama cuando una petición responde 401 (sección
  6.3).

## 4.2 Categorías (`/api/v1/categorias`)

#### GET `/api/v1/categorias`

- **Descripción:** lista las categorías del catálogo.
- **Método HTTP:** `GET`
- **Respuesta:** `200` (lista de categorías).
- **Autenticación:** No (pública).
- **Observaciones:** `orden` es el paso de la categoría en el asistente de armado; es `null` si la
  categoría no es un paso. Ejemplo: `[{ "codigo": "cpu", "nombre": "Procesadores (CPU)", "orden": 1 }, …]`.
- **Uso en el frontend:** carga inicial de la tienda, junto con los productos.

#### GET `/api/v1/categorias/{codigo}`

- **Descripción:** obtiene una categoría por su código.
- **Método HTTP:** `GET`
- **Respuesta:** `200` (la categoría), `404` (no existe).
- **Autenticación:** No (pública).
- **Uso en el frontend:** no lo usa: la tienda ya tiene todas las categorías en memoria.

#### POST `/api/v1/categorias`

- **Descripción:** crea una categoría.
- **Método HTTP:** `POST`
- **Datos de entrada:** `{ "codigo": "monitores", "nombre": "Monitores" }`
- **Respuesta:** `201` (creada), `400` (datos inválidos), `401`, `403`, `409` (ya existe ese código).
- **Autenticación:** Sí (ADMIN).
- **Observaciones:** el código tiene de 3 a 30 caracteres en minúsculas, números y guiones; el nombre,
  hasta 50. La categoría nueva no es un paso del asistente: esos pasos los fija la carga inicial, porque
  el recorrido depende de la tabla de compatibilidad.
- **Uso en el frontend:** panel de administración, «Categorías» › «Nueva categoría».

#### PUT `/api/v1/categorias/{codigo}`

- **Descripción:** edita el nombre de una categoría.
- **Método HTTP:** `PUT`
- **Datos de entrada:** `{ "codigo": "ram", "nombre": "Memorias RAM" }`
- **Respuesta:** `200` (actualizada), `400`, `401`, `403`, `404` (no existe).
- **Autenticación:** Sí (ADMIN).
- **Observaciones:** el código no cambia (manda el de la ruta) y el paso del asistente se conserva.
- **Uso en el frontend:** panel, «Categorías» › «Editar».

#### DELETE `/api/v1/categorias/{codigo}`

- **Descripción:** elimina una categoría.
- **Método HTTP:** `DELETE`
- **Respuesta:** `204` (eliminada, sin cuerpo), `401`, `403`, `404`, `409` (tiene productos o es un paso
  del asistente).
- **Autenticación:** Sí (ADMIN).
- **Uso en el frontend:** panel, «Categorías» › «Eliminar», con un diálogo de confirmación.

## 4.3 Productos (`/api/v1/productos`)

#### GET `/api/v1/productos`

- **Descripción:** lista los productos. Sin filtros devuelve todos.
- **Método HTTP:** `GET`
- **Datos de entrada:** parámetros opcionales `categoria` (código, por ejemplo `?categoria=cpu`) y `q`
  (texto en el nombre o el SKU, por ejemplo `?q=ryzen`).
- **Respuesta:** `200` (lista de productos).
- **Autenticación:** No (pública).
- **Observaciones:** cada producto trae también `nombreCategoria`, para no pedir la categoría aparte.
  Ejemplo de un elemento:

```json
{ "sku": "CPU-R5-7600", "nombre": "AMD Ryzen 5 7600", "descripcion": null, "precio": 249990.00,
  "descuento": 15, "stock": 18, "stockCritico": 5, "imagen": "resources/img/productos/CPU-R5-7600.webp",
  "video": null, "categoria": "cpu", "nombreCategoria": "Procesadores (CPU)" }
```

- **Uso en el frontend:** carga inicial de la tienda, sin filtros. La búsqueda y los filtros del catálogo
  trabajan sobre la copia en memoria.

#### GET `/api/v1/productos/{sku}`

- **Descripción:** obtiene un producto por su SKU.
- **Método HTTP:** `GET`
- **Respuesta:** `200` (el producto), `404` (no existe).
- **Autenticación:** No (pública).
- **Uso en el frontend:** no lo usa: la ficha del producto lee la copia en memoria.

#### POST `/api/v1/productos`

- **Descripción:** crea un producto.
- **Método HTTP:** `POST`
- **Datos de entrada:**

```json
{ "sku": "CPU-R5-7600", "nombre": "AMD Ryzen 5 7600",
  "descripcion": "Procesador de 6 nucleos, socket AM5", "precio": 249990, "descuento": 15,
  "stock": 18, "stockCritico": 5, "imagen": "resources/img/productos/CPU-R5-7600.webp",
  "video": "", "categoria": "cpu" }
```

- **Respuesta:** `201` (creado), `400` (datos inválidos), `401`, `403`, `404` (no existe la categoría),
  `409` (ya existe ese SKU).
- **Autenticación:** Sí (ADMIN).
- **Observaciones:** SKU de 3 a 50 caracteres; nombre hasta 100; descripción hasta 500; precio mayor o
  igual a 0 con hasta 10 dígitos enteros y 2 decimales (lo que cabe en `decimal(12,2)`); descuento entero
  de 0 a 90; stock y stock crítico enteros no negativos; imagen y video hasta 255. Un entero con
  decimales (por ejemplo `"descuento": 15.7`) responde 400 en vez de truncarse.
- **Uso en el frontend:** panel, «Productos» › «Nuevo producto».

#### PUT `/api/v1/productos/{sku}`

- **Descripción:** edita un producto.
- **Método HTTP:** `PUT`
- **Datos de entrada:** el mismo cuerpo que al crear.
- **Respuesta:** `200` (actualizado), `400`, `401`, `403`, `404` (no existe el producto o la categoría).
- **Autenticación:** Sí (ADMIN).
- **Observaciones:** el SKU no cambia: manda el de la ruta. Valen las mismas validaciones que al crear.
- **Uso en el frontend:** panel, «Productos» › «Editar».

#### DELETE `/api/v1/productos/{sku}`

- **Descripción:** elimina un producto.
- **Método HTTP:** `DELETE`
- **Respuesta:** `204` (eliminado), `401`, `403`, `404`, `409` (el producto figura en boletas).
- **Autenticación:** Sí (ADMIN).
- **Uso en el frontend:** panel, «Productos» › «Eliminar», con confirmación. Si responde 409, la interfaz
  muestra el mensaje del servidor.

## 4.4 Usuarios (`/api/v1/usuarios`)

#### GET `/api/v1/usuarios`

- **Descripción:** lista los usuarios.
- **Método HTTP:** `GET`
- **Respuesta:** `200` (lista de usuarios), `401`, `403`.
- **Autenticación:** Sí (ADMIN).
- **Observaciones:** la respuesta nunca incluye la contraseña.
- **Uso en el frontend:** al iniciar sesión un administrador, para el panel «Usuarios».

#### GET `/api/v1/usuarios/{run}`

- **Descripción:** obtiene un usuario por su RUN.
- **Método HTTP:** `GET`
- **Respuesta:** `200`, `401`, `403`, `404` (no existe).
- **Autenticación:** Sí (ADMIN).
- **Uso en el frontend:** no lo usa: el formulario de edición parte de la lista ya cargada.

#### POST `/api/v1/usuarios`

- **Descripción:** crea un usuario con el rol que elija el administrador.
- **Método HTTP:** `POST`
- **Datos de entrada:** los mismos campos del registro más `"tipoUsuario"` (`ADMIN`, `LOGISTICA` o
  `CLIENTE`), por ejemplo `"tipoUsuario": "LOGISTICA"`.
- **Respuesta:** `201` (creado), `400`, `401`, `403`, `409` (el RUN o el correo ya existen).
- **Autenticación:** Sí (ADMIN).
- **Observaciones:** la contraseña es obligatoria al crear.
- **Uso en el frontend:** panel, «Usuarios» › «Nuevo usuario».

#### PUT `/api/v1/usuarios/{run}`

- **Descripción:** edita un usuario.
- **Método HTTP:** `PUT`
- **Datos de entrada:** el mismo cuerpo que al crear.
- **Respuesta:** `200`, `400`, `401`, `403`, `404`, `409` (el correo es de otra cuenta, o se intenta cambiar
  el rol de la propia cuenta).
- **Autenticación:** Sí (ADMIN).
- **Observaciones:** el RUN no cambia (manda el de la ruta). La contraseña es opcional: si se omite o va
  `null`, se conserva la actual.
- **Uso en el frontend:** panel, «Usuarios» › «Editar». Si el campo de contraseña queda vacío, se envía
  `null`.

#### DELETE `/api/v1/usuarios/{run}`

- **Descripción:** elimina un usuario.
- **Método HTTP:** `DELETE`
- **Respuesta:** `204`, `401`, `403`, `404`, `409` (tiene boletas o es la cuenta en sesión).
- **Autenticación:** Sí (ADMIN).
- **Observaciones:** nadie puede eliminar su propia cuenta, así el sistema no se queda sin administrador
  por error.
- **Uso en el frontend:** panel, «Usuarios» › «Eliminar», con confirmación.

#### GET `/api/v1/usuarios/me`

- **Descripción:** devuelve la cuenta a la que pertenece el token.
- **Método HTTP:** `GET`
- **Respuesta:** `200` (la cuenta en sesión), `401` (sin sesión).
- **Autenticación:** Sí (cualquier rol con sesión).
- **Uso en el frontend:** al iniciar sesión (completa apellidos y correo), en «Mi perfil» y en el checkout
  (rellena los datos de envío del comprador).

#### PUT `/api/v1/usuarios/me`

- **Descripción:** edita los datos de la cuenta en sesión y, si se pide, su contraseña.
- **Método HTTP:** `PUT`
- **Datos de entrada:**

```json
{ "nombre": "Camila", "apellidos": "Soto Rojas", "correo": "camila@gmail.com",
  "fechaNacimiento": "2000-05-14", "comuna": "nunoa",
  "direccion": "Irarrazaval 2550, Nunoa", "contrasenaActual": "cliente123",
  "contrasenaNueva": "nueva1234" }
```

- **Respuesta:** `200` (actualizada), `400` (datos inválidos, contraseña actual incorrecta o nueva igual a
  la actual), `401`, `404` (no existe la comuna), `409` (el correo ya lo usa otra cuenta).
- **Autenticación:** Sí (cualquier rol con sesión).
- **Observaciones:** nunca cambia el RUN ni el rol. Para cambiar la contraseña se envían
  `contrasenaActual` y `contrasenaNueva`; si no, ambas van `null`. El token sigue siendo válido aunque
  cambie el correo.
- **Uso en el frontend:** página «Mi perfil».

## 4.5 Boletas (`/api/v1/boletas`)

#### GET `/api/v1/boletas`

- **Descripción:** lista las boletas, de la más reciente a la más antigua.
- **Método HTTP:** `GET`
- **Datos de entrada:** parámetro opcional `usuario` (RUN), solo para el personal.
- **Respuesta:** `200` (lista de boletas con su detalle), `401`, `403`.
- **Autenticación:** Sí. ADMIN y LOGISTICA ven todas; un CLIENTE solo las suyas, aunque envíe otro
  `usuario`.
- **Uso en el frontend:** al iniciar sesión. Alimenta «Mis compras» del cliente y «Órdenes» y «Reportes»
  del panel.

#### GET `/api/v1/boletas/{numero}`

- **Descripción:** obtiene una boleta con su detalle, neto, IVA y total.
- **Método HTTP:** `GET`
- **Respuesta:** `200`, `401`, `403`, `404` (no existe, o el cliente pide una que no es suya).
- **Autenticación:** Sí. ADMIN y LOGISTICA ven cualquiera; un CLIENTE solo las suyas.
- **Observaciones:** a un cliente, la boleta de otra cuenta o la de un invitado le responde 404, como si no
  existiera.
- **Uso en el frontend:** no lo usa: el detalle se arma con las boletas ya cargadas.

#### POST `/api/v1/boletas`

- **Descripción:** registra una compra.
- **Método HTTP:** `POST`
- **Datos de entrada:**

```json
{ "nombre": "Camila Soto", "correo": "camila@gmail.com", "direccion": "Irarrazaval 2550, Nunoa",
  "comuna": "nunoa", "entrega": "DOMICILIO", "medioPago": "Tarjeta terminada en 4242",
  "lineas": [ { "sku": "GPU-RTX4060", "cantidad": 2 } ] }
```

- **Respuesta:** `201` (boleta creada), `400` (datos inválidos), `401` (se envió un token inválido o
  vencido), `404` (no existe un producto o la comuna), `409` (sin stock suficiente).
- **Autenticación:** opcional. Con token, la boleta queda a nombre de la cuenta; sin token, es de
  invitado. La cuenta sale siempre del token, nunca del cuerpo.
- **Observaciones:** el cliente solo envía SKU y cantidad. Precios, envío y total los calcula el servidor
  en una sola transacción (sección 3). Las líneas con el mismo SKU se suman. Respuesta de ejemplo:

```json
{ "numero": "ORD-2026-0004", "usuario": "123456785", "fecha": "2026-11-22",
  "nombre": "Camila Soto", "correo": "camila@gmail.com", "direccion": "Irarrazaval 2550, Nunoa",
  "comuna": "nunoa", "entrega": "DOMICILIO", "medioPago": "Tarjeta terminada en 4242",
  "detalles": [ { "sku": "GPU-RTX4060", "nombreProducto": "NVIDIA GeForce RTX 4060 8 GB",
                  "cantidad": 2, "precioUnitario": 359991.00, "subtotal": 719982.00 } ],
  "subtotal": 719982.00, "costoEnvio": 0.00, "total": 719982.00, "neto": 605027.00, "iva": 114955.00 }
```

- **Uso en el frontend:** página «Checkout», al confirmar el pago.

## 4.6 Comunas (`/api/v1/comunas`)

#### GET `/api/v1/comunas`

- **Descripción:** lista las comunas de despacho, ordenadas por nombre.
- **Método HTTP:** `GET`
- **Datos de entrada:** ninguno.
- **Respuesta:** `200` con las 78 comunas.

```json
[ { "codigo": "alto-hospicio", "nombre": "Alto Hospicio" },
  { "codigo": "nunoa", "nombre": "Nunoa" },
  { "codigo": "vina-del-mar", "nombre": "Vina del Mar" } ]
```

- **Autenticación:** No (pública): el registro la necesita antes de que exista una sesión. Solo se lee; no hay
  rutas para crear, editar ni eliminar comunas.
- **Observaciones:** el `codigo` es el que se envía en `comuna` al registrarse, editar un usuario o comprar; uno
  inexistente responde 404. La lista sale de `comunas.csv`, que `CargaInicial` carga en cada arranque. No hay
  regiones: del despacho se encarga una empresa de logística que ya las conoce.
- **Uso en el frontend:** el select «Comuna» de «Registro», «Mi perfil», «Checkout» y del formulario de usuarios
  del panel.

# 5. Seguridad de la comunicación

- **Sin estado.** La API no guarda sesiones: cada petición trae su token. El filtro `JwtAuthFilter` lee la
  cabecera `Authorization: Bearer <token>`, verifica la firma y la vigencia, y deja al usuario autenticado
  con su rol. Las reglas de acceso están todas en `SeguridadConfig`.
- **Dos tokens.** El de acceso dura 15 minutos y el de renovación 7 días. Ambos son JWT firmados con
  HS256 (HMAC con SHA-256) y llevan el correo (`sub`), el RUN, el rol, el tipo (`acceso` o `renovacion`)
  y el vencimiento. El tipo impide usar uno en lugar del otro.
- **401 frente a 403.** Sin token, o con un token alterado, vencido o del tipo equivocado, la API responde
  401, también en las rutas públicas. Con un rol sin permiso responde 403.
- **Identidad desde el token.** La cuenta de una compra o de una consulta de boletas sale siempre del
  token, nunca del cuerpo ni de la URL: un cliente no puede hacerse pasar por otro.
- **CORS.** La API solo acepta peticiones del navegador desde los orígenes del frontend
  (`http://localhost:5173` y `http://localhost:8081`), con los métodos GET, POST, PUT y DELETE y la
  cabecera `Authorization`.
- **Contraseñas.** Se cifran con BCrypt y ninguna respuesta las incluye.
- **En el frontend.** Los tokens se guardan en `sessionStorage`: recargar la página mantiene la sesión y
  cerrar la pestaña la termina. Las rutas privadas de la interfaz (`RutaProtegida`) se ocultan según el
  rol, pero quien decide es la API.

| Recurso | Invitado | Cliente | Logística | Administrador |
|------------------------------|----------------|----------------|----------------|----------------------|
| Leer productos y categorías | Sí | Sí | Sí | Sí |
| Crear, editar o eliminar productos y categorías | No (401) | No (403) | No (403) | Sí |
| Mantenedor de usuarios | No (401) | No (403) | No (403) | Sí |
| Ver y editar la propia cuenta (`/usuarios/me`) | No (401) | Sí | Sí | Sí |
| Consultar boletas | No (401) | Solo las suyas | Todas | Todas |
| Comprar (`POST /boletas`) | Sí, como invitado | Sí, a su nombre | Sí, a su nombre | Sí, a su nombre |

# 6. Integración con el frontend

## 6.1 Arquitectura de la integración

El frontend no llama a `fetch` desde las páginas. Cada petición recorre las mismas capas, y cada capa
tiene una sola responsabilidad (Figura 2).

![Figura 2. Recorrido de una petición desde la interfaz hasta MariaDB y de vuelta.](img/flujo-integracion.png){width=88%}

| Capa | Archivo | Responsabilidad |
|-----------------|-------------------------|----------------------------------------------------------|
| Cliente HTTP | `services/api.js` | Arma cada petición con la URL base (`VITE_API_URL`) y el token; renueva el token una vez ante un 401; nunca lanza: devuelve `{ ok, estado, datos }` o `{ ok: false, estado, mensaje, errores }`. |
| Recursos | `services/recursos.js` | Una función por endpoint (`listarProductos`, `comprar`, `editarMiCuenta`…). |
| Adaptadores | `services/adaptadores.js` | Traducen entre la forma de la API y la de la interfaz: `""` ↔ `null`, `detalles` → ítems de orden, correo en minúsculas, `registroParaApi` y `perfilParaApi` envían solo la comuna. |
| Datos | `data/datos.js` | Guarda en memoria lo que entregó la API y expone lectura síncrona y escritura (`crearProducto`, `crearOrden`…). |
| Contextos | `context/DatosProvider.jsx` y `SesionProvider.jsx` | Disparan la carga, avisan a la interfaz de cada cambio y manejan el inicio y el cierre de sesión. |

## 6.2 Pantallas y endpoints

| Pantalla o acción | Endpoints | Qué hace la interfaz con la respuesta |
|----------------------|------------------------------------|------------------------------------------|
| Abrir la tienda (cualquier ruta) | `GET /productos`, `GET /categorias` y `GET /comunas`, en paralelo | Guarda el catálogo y las comunas en memoria. Si falla, muestra «No pudimos cargar la tienda» con un botón «Reintentar». |
| Iniciar sesión | `POST /auth/login` y luego `GET /usuarios/me` | Guarda los tokens en `sessionStorage` y completa el nombre en el encabezado. Un 401 muestra «Correo o contrasena incorrectos.». |
| Después de iniciar sesión | `GET /boletas` y, si es administrador, `GET /usuarios`, en paralelo | Llena «Mis compras», «Órdenes», «Reportes» y «Usuarios». |
| Registro | `POST /auth/registro` | El select «Comuna» usa las comunas ya cargadas. Confirma la cuenta creada o muestra el mensaje del servidor (por ejemplo, RUN repetido). |
| Mi perfil | `GET /usuarios/me` y `PUT /usuarios/me` | Muestra y guarda los datos; refleja el nombre nuevo en la sesión. |
| Checkout | Con sesión, `GET /usuarios/me`; al pagar, `POST /boletas`, luego el catálogo (`GET /productos`, `GET /categorias` y `GET /comunas`) y `GET /boletas` | Rellena los datos del comprador, registra la compra, muestra la boleta y vuelve a leer el stock. |
| Panel › Productos | `POST`, `PUT` o `DELETE /productos…`, luego el catálogo (`GET /productos`, `GET /categorias` y `GET /comunas`) | Vuelve al listado con el aviso «se guardo correctamente» o muestra el error del servidor. |
| Panel › Categorías | `POST`, `PUT` o `DELETE /categorias…`, luego el catálogo | Igual que productos. |
| Panel › Usuarios | `POST`, `PUT` o `DELETE /usuarios…`, luego `GET /boletas` y `GET /usuarios` | Igual que productos. |
| Catálogo, ficha, carrito, asistente, órdenes, críticos y reportes | Ninguno propio | Leen la copia en memoria: navegar entre ellas no genera peticiones. |
| Cualquier petición con el token vencido | `POST /auth/refresh` y se repite la petición | La vista sigue funcionando sin que el usuario lo note. |

## 6.3 Flujo de datos de las operaciones principales

**Carga de la tienda.** Al abrir cualquier página, `DatosProvider` pide productos, categorías y comunas en
paralelo (`Promise.all`). Mientras llegan muestra «Cargando…». Con la respuesta, `data/datos.js` convierte
cada producto con su adaptador y lo guarda en memoria, junto con las categorías y las comunas; desde ese momento la interfaz lee sin esperar a la
red. Si había una sesión guardada, pide también sus boletas.

**Inicio de sesión.** `SesionProvider` envía el correo en minúsculas y la contraseña a `/auth/login`. Con
los tokens guardados, pide `/usuarios/me`, porque el login no trae apellidos ni correo. Cuando cambia la
cuenta, `DatosProvider` carga las boletas de esa cuenta y, para un administrador, los usuarios. Al cerrar
sesión, descarta los datos privados.

**Compra.** El checkout envía a `POST /boletas` los datos del comprador, la entrega, el medio de pago y
las líneas (`sku` y `cantidad`, con los SKU repetidos ya sumados). El servidor calcula todo y responde la
boleta completa. Con o sin éxito, el frontend vuelve a leer el catálogo, porque el stock pudo cambiar. Con
éxito, guarda la boleta en `sessionStorage` (un invitado no puede volver a pedirla a la API) y recarga las
boletas de la cuenta.

**Escritura en el panel.** Cada operación es una petición. Si la API la acepta, el frontend vuelve a cargar
lo que cambió (el catálogo para productos y categorías; boletas y usuarios para usuarios) y `DatosProvider`
avisa a la interfaz. Si la rechaza, no cambia nada y muestra el mensaje del servidor.

**Token vencido.** Si una petición responde 401 y hay sesión, `api.js` llama una vez a `/auth/refresh` y
repite la petición con el token nuevo. Si varias peticiones fallan a la vez, comparten la misma
renovación. Si no se puede renovar, cierra la sesión: un `GET` se repite sin token (así el catálogo sigue
cargando), pero un `POST` no, para que una compra no pase a ser de invitado sin aviso.

## 6.4 Por qué el flujo de datos es eficiente

- **Pocas peticiones.** Abrir la tienda cuesta tres peticiones en paralelo (más las boletas, si ya había
  sesión), e iniciar sesión, tres o cuatro. Después, navegar por el catálogo, la ficha, el carrito, el
  asistente o los reportes no genera ninguna, porque esas vistas leen la copia en memoria.
- **Respuestas que bastan.** Cada producto trae el nombre de su categoría y cada boleta trae su detalle,
  subtotal, envío, neto, IVA y total. La interfaz no necesita una segunda petición para mostrarlos.
- **El servidor calcula.** El frontend envía solo SKU y cantidad; el servidor pone los precios, el envío y
  el número en una sola transacción. El cliente no puede manipular el precio y la petición es mínima.
- **Recarga solo lo que cambió.** Después de cambiar productos o categorías se recarga el catálogo, y
  después de cambiar usuarios, las boletas y los usuarios. Solo la compra recarga las dos partes, porque
  cambia el stock y agrega una boleta. El catálogo se lee junto con las comunas, así que cada recarga del
  catálogo vuelve a pedir también esa lista pública y pequeña (78 filas).
- **Validación en los dos lados.** El frontend valida con las mismas reglas que la API (por ejemplo, el
  precio con hasta 2 decimales), así un error de formato se detecta antes de enviar. La API valida de
  nuevo, porque no confía en el cliente.
- **Errores uniformes.** Toda respuesta de error trae `estado`, `mensaje` y `errores`; el cliente HTTP la
  convierte en un resultado que la interfaz muestra tal cual, sin `try/catch` en cada página.
- **Renovación transparente.** Un token vencido se renueva con una sola petición compartida, sin pedir
  al usuario que vuelva a iniciar sesión.
- **Sin estado en el servidor.** La API no guarda sesiones: cada petición trae su token y se atiende por
  separado, así que varias instancias de la API podrían atender al mismo usuario.

## 6.5 Limitaciones conocidas del flujo

- Después de cada escritura se recarga el catálogo completo. Con 9 productos son dos peticiones pequeñas;
  con miles convendría paginar o actualizar solo el registro cambiado.
- No hay caché HTTP (`ETag`): un cambio que haga otro usuario, como el stock que baja por una compra
  ajena, se ve al recargar la página o al terminar una compra propia.
- Un invitado solo ve su boleta justo después de comprar, en la misma pestaña: la API no se la entrega
  sin sesión.

# 7. Pruebas y resultados de la comunicación

## 7.1 Pruebas automatizadas

**Backend: 160 pruebas, todas en verde** (`cd backend && mvn test`, JUnit 5, Mockito y MockMvc; corrida
del 29-11-2026). No usan MariaDB: las de servicio simulan los repositorios y las que arrancan la
aplicación completa usan H2 en memoria.

| Clase | Pruebas | Qué comprueba |
|---------------------------------|-----------:|-------------------------------------------------------|
| `AuthControllerTest` | 8 | Login, registro y renovación por HTTP: 200, 201, 400, 401 y 409; el registro sin comuna da 400 y la respuesta no trae región |
| `BoletaControllerTest` | 11 | Compra de invitado y con cuenta, validaciones, sin stock, y que un cliente solo vea lo suyo |
| `ProductoControllerTest` | 7 | Productos por HTTP: 201, 204, 400 por campo y por JSON mal formado, 404 y 409 |
| `RutasVersionadasTest` | 8 | Cada recurso responde en `/api/v1` y la ruta sin versión ya no existe |
| `ResponseEntityHandlerTest` | 6 | Cada excepción se convierte en su `ErrorResponse` |
| `JwtServiceTest` | 10 | Tokens de acceso y renovación: tipo, vencimiento, firma HS256, firma alterada, otra clave |
| `SeguridadWebTest` | 16 | Las rutas con el filtro de seguridad real: 200, 401 y 403 según el rol; las comunas se ven sin sesión |
| `AuthServiceTest` | 8 | Credenciales, mismo error para correo o contraseña, registro siempre Cliente, renovación |
| `BoletaServiceTest` | 22 | Precio congelado con descuento, envío, IVA, stock, correlativo, transacción sin cambios si falla y comuna inexistente sin tocar el stock |
| `CategoriaServiceTest` | 9 | Código repetido, categoría con productos, y pasos del asistente que no se eliminan y se conservan al editar |
| `ComunaServiceTest` | 4 | Lista de comunas, búsqueda por código y comuna inexistente (404) |
| `ProductoServiceTest` | 7 | SKU repetido, categoría inexistente, el SKU no cambia al editar, producto con boletas |
| `UsuarioServiceTest` | 23 | Contraseña cifrada y nunca en la respuesta, RUN, correo único, contraseña opcional al editar, propia cuenta, perfil y comuna inexistente |
| `SwaggerTest` | 14 | Arranca la aplicación con H2: toda ruta documentada, un entero con decimales responde 400, las 78 comunas de la carga inicial, y el registro y la compra con comuna inexistente responden 404 |
| `ValidadorRunTest` | 7 | Dígito verificador del RUN (módulo 11) |

**Frontend: 857 pruebas en 90 archivos, todas en verde** (`cd frontend && npm run test:run`, Vitest y
Testing Library; corrida del 29-11-2026). Las páginas se prueban contra `src/testing/apiFalsa.js`, un
`fetch` simulado con los mismos endpoints, permisos y errores que el backend (401, 403, 409, stock,
boletas por cuenta). Así cada prueba recorre el camino real de la integración: página, contexto, datos,
adaptador y cliente HTTP. `services/api.test.js` prueba además el cliente HTTP: cabecera del token,
renovación única y compartida, cierre de sesión y conversión de errores.

## 7.2 Pruebas de comunicación con la API

El 22-11-2026 se ejecutaron estas peticiones con `curl` contra la API real, levantada con H2 en memoria y
la carga inicial (mismo código que con MariaDB; solo cambia la base). La columna «Obtenido» es la salida
real de cada petición.

| # | Prueba | Petición | Esperado | Obtenido |
|------:|---------------|--------------------------|---------------|-------------------------------------|
| 1 | Login correcto | `POST /auth/login` (admin) | 200 con tokens | 200 con `accessToken` y `refreshToken` |
| 2 | Contraseña incorrecta | `POST /auth/login` | 401 | 401 «Correo o contrasena incorrectos.» |
| 3 | Registro nuevo | `POST /auth/registro` | 201, rol Cliente | 201 con `"tipoUsuario": "CLIENTE"` |
| 4 | RUN repetido | `POST /auth/registro` | 409 | 409 «Ya existe un usuario con el RUN 111111111.» |
| 5 | Renovar | `POST /auth/refresh` con el token de renovación | 200 | 200 con tokens nuevos |
| 6 | Renovar con el de acceso | `POST /auth/refresh` | 401 | 401 «El token no es de tipo renovacion.» |
| 7 | Sin sesión | `GET /usuarios` | 401 | 401 «Debes iniciar sesion para usar este recurso.» |
| 8 | Rol sin permiso | `GET /usuarios` (Cliente) | 403 | 403 «No tienes permiso para usar este recurso.» |
| 9 | Rol con permiso | `GET /usuarios` (Admin) | 200 | 200, lista sin contraseñas |
| 10 | Cuenta en sesión | `GET /usuarios/me` (Cliente) | 200, la del token | 200, RUN 123456785 |
| 11 | Token alterado | `GET /productos` con un carácter cambiado | 401 | 401 «El token es invalido o esta vencido.» |
| 12 | Logística escribe | `POST /productos` (Logística) | 403 | 403 |
| 13 | Logística lee boletas | `GET /boletas` (Logística) | 200, todas | 200, todas las boletas |
| 14 | Ruta sin versión | `GET /api/productos` sin token | 401 | 401 |
| 15 | Ruta sin versión | `GET /api/productos` con token | 404 | 404 «No existe la ruta /api/productos.» |
| 16 | Catálogo | `GET /productos` | 200 | 200 con los 9 productos |
| 17 | Filtro | `GET /productos?categoria=cpu` | 200, solo `cpu` | 200 con CPU-R5-7600 |
| 18 | Crear producto | `POST /productos` (Admin) | 201 | 201 con `nombreCategoria` incluido |
| 19 | SKU repetido | `POST /productos` | 409 | 409 «Ya existe un producto con el codigo DOC-001.» |
| 20 | Entero con decimales | `POST /productos`, descuento 15.7 | 400 | 400 «El cuerpo de la solicitud no es valido.» |
| 21 | Precio negativo | `POST /productos`, precio -5 | 400 por campo | 400 con `errores.precio` «El precio no puede ser negativo.» |
| 22 | Categoría inexistente | `POST /productos` | 404 | 404 «No existe la categoria nada.» |
| 23 | Editar producto | `PUT /productos/DOC-001` | 200 | 200 con el nombre y el stock nuevos |
| 24 | Eliminar producto | `DELETE /productos/DOC-001` | 204 | 204 sin cuerpo |
| 25 | Producto eliminado | `GET /productos/DOC-001` | 404 | 404 «No existe el producto DOC-001.» |
| 26 | Compra con cuenta | `POST /boletas` (Cliente), dos líneas del mismo SKU | 201 a su nombre, stock descontado | 201 ORD-2026-0004 a nombre de 123456785, una línea con cantidad 2, envío 0 (sobre $200.000); stock de GPU-RTX4060 de 11 a 9 |
| 27 | Sin stock | `POST /boletas`, cantidad 999 | 409 | 409 «Sin stock suficiente: NVIDIA GeForce RTX 4060 8 GB (quedan 9).» |
| 28 | Cantidad con decimales | `POST /boletas`, cantidad 1.5 | 400 | 400 |
| 29 | Boletas del cliente | `GET /boletas` (Cliente) | 200, solo las suyas | 200, 3 boletas, todas de 123456785 |
| 30 | Boleta ajena | `GET /boletas/ORD-2026-0002` (Cliente) | 404 | 404 «No existe la boleta ORD-2026-0002.» |
| 31 | Producto con boletas | `DELETE /productos/SSD-NVME-1TB` | 409 | 409 «No se puede eliminar el producto SSD-NVME-1TB: figura en boletas.» |
| 32 | CORS desde el frontend | `OPTIONS /productos` desde `http://localhost:5173` | 200 con cabeceras CORS | 200, `Access-Control-Allow-Origin: http://localhost:5173`, métodos GET, POST, PUT y DELETE, cabeceras `authorization` y `content-type` |
| 33 | CORS desde otro sitio | `OPTIONS /productos` desde `http://malo.com` | Rechazado | 403 sin cabeceras CORS |
| 34 | Comunas sin sesión | `GET /comunas` | 200 con las 78, sin región | 200 con 78 comunas, de `alto-hospicio` a `vina-del-mar`, cada una con solo `codigo` y `nombre` |
| 35 | Registro sin región | `POST /auth/registro` con `comuna` y sin `region` | 201 | 201 con `"comuna": "vina-del-mar"` y sin clave `region` |
| 36 | Comuna inexistente al registrarse | `POST /auth/registro`, comuna `RM-04` | 404 | 404 «No existe la comuna RM-04.» |
| 37 | Comuna inexistente al comprar | `POST /boletas`, comuna `no-existe` | 404 y stock intacto | 404 «No existe la comuna no-existe.»; el stock de PER-KB-MECH sigue en 25 |
| 38 | Compra con una comuna válida | `POST /boletas` (invitado), comuna `padre-las-casas` | 201 | 201 ORD-2026-0004 con `"comuna": "padre-las-casas"`; stock de PER-KB-MECH de 25 a 24 |

Las 33 primeras se ejecutaron el 22-11-2026 y las filas 34 a 38 el 29-11-2026, al reemplazar las regiones por la
tabla `comunas` (API con H2 y la carga inicial). Las 38 peticiones respondieron lo esperado. Ese día también se
comprobó en MariaDB que la base rechaza borrar una comuna en uso (error 1451) y asignar una inexistente a un
usuario (error 1452).

## 7.3 Verificación desde el frontend

Las siguientes capturas muestran la interfaz junto a la pestaña «Red» de las herramientas de desarrollo
del navegador, con el sistema levantado en Docker sobre MariaDB.

> **Pantallazo pendiente: `img/01-swagger.png`.** Swagger UI con los seis grupos de endpoints.

*Figura 3. Swagger UI documenta los 24 endpoints de la versión 1.*

> **Pantallazo pendiente: `img/02-catalogo.png`.** Catálogo con `GET /api/v1/productos` en 200.

*Figura 4. Al abrir la tienda, el frontend pide productos y categorías y muestra el catálogo.*

> **Pantallazo pendiente: `img/03-login.png`.** `POST /api/v1/auth/login` en 200 con los tokens en la
> respuesta.

*Figura 5. El inicio de sesión recibe los tokens JWT y luego pide la cuenta con `/usuarios/me`.*

> **Pantallazo pendiente: `img/04-login-error.png`.** Contraseña incorrecta: 401 y el aviso en la
> interfaz.

*Figura 6. Un 401 del login se muestra como «Correo o contrasena incorrectos.».*

> **Pantallazo pendiente: `img/05-crear-producto.png`.** `POST /api/v1/productos` en 201 y el aviso de
> producto guardado.

*Figura 7. El administrador crea un producto y vuelve al listado con el aviso.*

> **Pantallazo pendiente: `img/06-compra.png`.** `POST /api/v1/boletas` en 201 y la boleta en pantalla.

*Figura 8. La compra devuelve la boleta calculada por el servidor.*

> **Pantallazo pendiente: `img/07-sin-stock.png`.** Compra sin stock: 409 y el mensaje en la interfaz.

*Figura 9. Sin stock suficiente, la API responde 409 y la interfaz muestra su mensaje.*

> **Pantallazo pendiente: `img/08-mis-compras.png`.** «Mis compras» con `GET /api/v1/boletas` en 200.

*Figura 10. Un cliente solo recibe sus propias boletas.*

> **Pantallazo pendiente: `img/09-logistica.png`.** Panel de productos de Logística, en solo lectura y sin
> botones para editar ni eliminar.

*Figura 11. El administrador logístico solo lee productos y órdenes.*

> **Pantallazo pendiente: `img/10-eliminar-409.png`.** Eliminar un producto que está en boletas: 409 y el
> mensaje del servidor.

*Figura 12. Un producto con boletas no se puede eliminar.*

> **Pantallazo pendiente: `img/11-mariadb.png`.** Consulta a `boletas` y `detalles_boleta` en MariaDB
> después de la compra.

*Figura 13. La compra hecha desde la interfaz queda guardada en MariaDB.*

## 7.4 Pruebas de extremo a extremo manuales

Se hicieron el 07-11-2026 en Chrome, con la API en H2 en memoria y el frontend de desarrollo apuntando a
ella (la última fila, con Docker). Cada flujo se comprobó en la interfaz y en la respuesta de la API.

| Flujo | Resultado |
|------------------------------|----------------------------------------------------------------------|
| Compra de un cliente con despacho | Boleta a nombre de su RUN, stock descontado y visible en «Mis compras» |
| Compra de un invitado y recarga de la confirmación | La boleta se sigue viendo después de recargar |
| Tarjeta rechazada | Sin boleta y con el carrito intacto |
| Retiro en tienda | Envío gratis en la boleta |
| Registro | RUN repetido → 409 con mensaje; la cuenta nueva inicia sesión |
| Perfil | Cambiar el correo mantiene la sesión; contraseña actual incorrecta → error; la nueva funciona y la anterior da 401 |
| Panel del administrador | Productos: errores por campo (400), SKU repetido (409), crear y editar; producto con boletas → 409. Categorías: crear, editar y eliminar. Usuarios: crear y editar |
| Logística | Productos y órdenes solo en lectura, sin «Usuarios» en el menú |
| Cliente en `/admin` | «Acceso denegado» |
| Token de acceso vencido | Se renueva solo y la vista sigue funcionando |
| Backend detenido | «No pudimos cargar la tienda»; «Reintentar» se recupera al volver la API |
| Docker (`:8081` → `:8080`) | La web compilada llama a la API sin errores de CORS |

# 8. Conclusiones y limitaciones conocidas

La API expone el CRUD de categorías, productos y usuarios, la compra y la consulta de boletas, la lista de
comunas y la autenticación, todo versionado en `/api/v1` y documentado en Swagger. El frontend la consume a través de
una sola capa de servicios que agrega el token, renueva la sesión y convierte los errores, y guarda los
datos en memoria para que la navegación no dependa de la red. Las 160 pruebas del backend, las 857 del
frontend y las 38 peticiones de la sección 7.2 confirman que la comunicación funciona, incluidos los
casos de error.

Limitaciones conocidas:

- Los tokens no se pueden revocar: un token de renovación robado sirve hasta que vence (7 días).
- No hay límite de intentos de inicio de sesión.
- Un cambio de rol se aplica cuando el usuario renueva su token, no al instante.
- Las tablas las crea JPA en cada arranque (`ddl-auto: create-drop`), sin migraciones versionadas: es un entorno
  de pruebas y los datos, incluidas las compras de una demo, se pierden al detener la API.
- El correlativo de la boleta se calcula leyendo la última del año: dos compras simultáneas podrían pedir
  el mismo número. La base rechaza la segunda, que responde 409 sin cambiar nada.
