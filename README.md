# Ensambla.me

Tienda online de componentes de PC con asistente de armado guiado por compatibilidad.
Frontend React + Vite que consume una API REST Spring Boot con MariaDB (sección 11).
Duoc UC · DSY1104 Desarrollo Fullstack II · Evaluación 3.
ERS rev. 4.2 (02-12-2026), Daniel Muñoz. La versión formal IEEE 830 (`ERS - Ensambla.me.docx`, en la raíz) es
un entregable aparte (sección 12.1).

## Índice

- [1. Ejecución](#1-ejecución)
- [2. Stack y restricciones](#2-stack-y-restricciones)
- [3. Arquitectura](#3-arquitectura)
  - [3.1 Composición de vistas](#31-composición-de-vistas)
  - [3.2 Estado en el cliente](#32-estado-en-el-cliente)
  - [3.3 Roles](#33-roles)
  - [3.4 Capas y carpetas](#34-capas-y-carpetas)
  - [3.5 Componentes](#35-componentes)
  - [3.6 Hooks](#36-hooks)
- [4. Modelo de datos de la interfaz](#4-modelo-de-datos-de-la-interfaz)
- [5. Reglas de validación](#5-reglas-de-validación)
- [6. Requisitos funcionales](#6-requisitos-funcionales)
- [7. Requisitos no funcionales](#7-requisitos-no-funcionales)
- [8. Fuera de alcance](#8-fuera-de-alcance)
- [9. Desviaciones respecto del Anexo 1](#9-desviaciones-respecto-del-anexo-1)
- [10. Pruebas](#10-pruebas)
- [11. Backend (API REST)](#11-backend-api-rest)
- [12. Evaluación 3: estado y entregables](#12-evaluación-3-estado-y-entregables)

## 1. Ejecución

Requiere Node ≥ 22.22.

```
cd frontend
npm install
npm run dev        # http://localhost:5173/
npm test           # Vitest en modo watch (npm run test:run: una sola pasada)
npm run coverage   # cobertura v8: tabla en consola + coverage/index.html
npm run build      # salida en dist/
npm run lint
```

Para levantar todo el sistema (base, API y tienda) con Docker basta `docker compose up -d --build` en la
raíz del repositorio (ver [11.2](#112-cómo-ejecutarlo)). La tienda también se puede servir sola, compilada
con Docker y sin tener Node instalado: `docker compose up -d --build` en `frontend/` (http://localhost:8081). El contenedor compila y arranca sin las otras partes, pero la tienda
necesita la API en marcha: sin ella muestra «No pudimos cargar la tienda» con un botón para reintentar
(ver [11.2](#112-cómo-ejecutarlo)).

La aplicación usa la API de `backend/` (ver [11.2](#112-cómo-ejecutarlo) y [12.8](#128-integración-del-frontend-con-la-api)):
catálogo, categorías, usuarios, boletas, registro, login y compra salen de ella. Para desarrollar hace falta
tener la API en marcha (`http://localhost:8080`); otra URL se define en `frontend/.env.local` con
`VITE_API_URL=http://servidor:8080/api/v1`. Las cuentas de abajo son las que carga el backend.

| Rol                     | Correo             | Contraseña   |
|-------------------------|--------------------|--------------|
| Administrador           | `admin@duoc.cl`    | `admin1234`  |
| Administrador logístico | `bodega@duoc.cl`   | `bodega123`  |
| Cliente                 | `camila@gmail.com` | `cliente123` |

Pago simulado en `/checkout` (no hay cobro real ni se guarda la tarjeta). Tarjetas de prueba:
`4242 4242 4242 4242` aprueba, `4000 0000 0000 0002` la rechaza el emisor y
`4000 0000 0000 9995` por fondos insuficientes; cualquier vencimiento futuro (MM/AA) y CVV de
3 o 4 dígitos. Se puede comprar sin sesión. Cada compra crea una orden con su boleta y descuenta
el stock.

## 2. Stack y restricciones

- React 19 con Vite 8 (JSX), React Router 8 y Bootstrap 5.3.8 por npm, sin CDN.
- Pruebas con Vitest 5, Testing Library y jsdom. Lint con ESLint 10.
- Los datos vienen de la API REST con `fetch` (`src/services/`) y se guardan en memoria (`src/data/datos.js`); el carrito
  y la sesión usan Web Storage. Las comunas también las entrega la API (`GET /comunas`); compatibilidad, roles y blogs siguen en `src/data/semillas.js`.
- Una hoja de estilos propia (`src/styles/style.css`), sin atributos `style=""`.
- HTML semántico y diseño responsivo con la grilla de Bootstrap.
- Navegadores objetivo: Chrome, Firefox y Edge actuales.

## 3. Arquitectura

```mermaid
flowchart LR
  M["main.jsx<br/>BrowserRouter"] --> S["SesionProvider"]
  S --> D["DatosProvider"]
  D --> C["CarritoProvider"]
  C --> R["Routes (App.jsx)"]
  R --> P["pages/ · pages/admin/"]
  P --> K["components/ · hooks/"]
  P --> L["logic/ (reglas sin DOM)"]
  P --> X["data/datos.js<br/>copia en memoria + escrituras"]
  X --> Y["services/ (fetch)"]
  Y --> API["API REST /api/v1"]
  S --> SS["sessionStorage:<br/>sesion (tokens JWT), ultimaBoleta"]
  C --> LS["localStorage: carrito"]
```

### 3.1 Composición de vistas

`App.jsx` envuelve las rutas en `SesionProvider`, `DatosProvider` (carga las listas de la API, expone las
escrituras y vuelve a renderizar tras cada cambio) y `CarritoProvider`, de afuera hacia adentro. Las rutas se agrupan en tres
diseños (`components/layout/Layouts.jsx`): tienda con barra lateral de categorías, tienda sin ella y
panel de administración. Las vistas protegidas usan `RutaProtegida`.

```
src/
├── main.jsx, App.jsx
├── pages/            Inicio, Productos, Producto, Categorias, Ofertas, Armado, Carrito,
│   │                 Checkout, PagoCorrecto, PagoError, Perfil, MisCompras, MiCompra,
│   │                 Blogs, Blog, Nosotros, Contacto, Registro, Login, Creditos,
│   │                 NoEncontrada
│   └── admin/        Resumen, Productos, FormularioProducto, Criticos, Categorias,
│                     FormularioCategoria, Usuarios, Usuario, FormularioUsuario,
│                     Ordenes, Orden, Reportes
├── components/       Alerta, Boleta, BotonAgregar, CajaBusqueda, Campo, CampoCorreo,
│   │                 EstadoVacio, FiltrosCatalogo, ImagenProducto, Indicador,
│   │                 ModalConfirmacion, PrecioProducto, RejillaProductos, ResumenPedido,
│   │                 RutaProtegida, SelectComuna, TablaBarras, TablaOrdenes,
│   │                 TarjetaProducto, Toasts
│   └── layout/       Header, Nav, Aside, AsideAdmin, Footer, Layouts
├── context/          datos, sesion, carrito (contexto y hook) + sus *Provider.jsx
├── hooks/            useFormulario, useCriterios, useEliminacion, useTitulo
├── logic/            armado, busqueda, carrito, catalogo, checkout, ordenes, pago,
│                     precios, reportes, stock (reglas puras, sin DOM ni almacenamiento)
├── services/         api.js (fetch, token y renovación), recursos.js (un método por endpoint), adaptadores.js
├── data/             datos.js (copia en memoria y escrituras), semillas.js (compatibilidad, roles, blogs y los datos
│                     con que parte la API simulada de las pruebas, entre ellos las 78 comunas)
├── testing/          apiFalsa.js (la API simulada con que corren las pruebas)
├── utils/            formato, recursos, validaciones
├── styles/style.css
└── setupTests.js, testUtils.jsx, *.test.js(x) (junto al archivo que prueban)
public/resources/     img/ (productos/<SKU>.webp, SVG), video/ensamblame.mp4
```

### 3.2 Estado en el cliente

| Almacén          | Clave                                                          | Contenido                                                                                          | Vida                                      |
|------------------|----------------------------------------------------------------|----------------------------------------------------------------------------------------------------|-------------------------------------------|
| `localStorage`   | `carrito`                                                      | JSON `[{linea, producto, cantidad, armado}]` (`armado` es `null` en las sueltas); si es corrupto, se reinicia vacío | Persistente; no se borra al cerrar sesión |
| `sessionStorage` | `sesion`                                                       | Tokens JWT (`accessToken`, `refreshToken`), RUN, nombre, apellidos, correo y rol                   | Hasta el logout o cerrar la pestaña; recargar la mantiene |
| `sessionStorage` | `ultimaBoleta`                                                 | La boleta que devolvió la última compra (un invitado no puede volver a pedirla a la API)           | Hasta cerrar sesión o la pestaña          |

Productos, categorías, usuarios y boletas **no se guardan en el navegador**: `data/datos.js` los mantiene en memoria,
cargados de la API al abrir la app y al iniciar o cerrar sesión, y los vuelve a leer tras cada escritura.

### 3.3 Roles

| Rol                     | Acceso                                                                                                                  |
|-------------------------|-------------------------------------------------------------------------------------------------------------------------|
| Cliente                 | Tienda pública, compra con o sin sesión, `/perfil` y `/mis-compras`                                                     |
| Administrador           | Lo anterior y el panel completo: Resumen, Productos, Críticos, Categorías, Usuarios, Órdenes, Reportes y Mi perfil      |
| Administrador logístico (el «Vendedor» del Anexo 1) | Productos (solo lectura), Críticos, Órdenes (solo lectura) y Mi perfil. El resto del menú no existe en el DOM, y «Mis compras» tampoco aparece en el encabezado (la ruta le muestra «Acceso denegado») |

`RutaProtegida roles={[…]}`: sin sesión redirige a `/login?destino=…`; con un rol no autorizado
muestra «Acceso denegado» y no renderiza la vista. Tras iniciar sesión, el Administrador llega a
`/admin`, el logístico a `/admin/productos` y el cliente a `/`.

### 3.4 Capas y carpetas

```
pages → components    pages → context       context → data
pages / context → logic    pages / components → hooks, utils
data / context → services (fetch)    services → context/sesion (lee y renueva los tokens)
```

| Carpeta | Archivos | Objetivo |
|---|---|---|
| `src/` | `main.jsx`, `App.jsx` | Monta React con Bootstrap y el CSS propio; `App` define las rutas con layouts anidados y `RutaProtegida` |
| `context/` | `datos`, `sesion`, `carrito` (+ `*Provider.jsx`) | Datos de la API con re-render; sesión con tokens en `sessionStorage`; líneas del carrito en `localStorage` |
| `services/` | `api`, `recursos`, `adaptadores` | Cliente `fetch` (Bearer, renovación de token, errores), un método por endpoint y traducción entre la forma de la API y la de la interfaz |
| `data/` | `datos`, `semillas`, `creditos` | Copia en memoria de lo que entrega la API (incluidas las comunas) y sus escrituras; compatibilidad, roles y blogs; créditos |
| `logic/` | `catalogo`, `busqueda`, `precios`, `stock` | Filtros y orden, búsqueda, precio vigente y stock |
| | `carrito`, `checkout`, `pago` | Líneas, entrega, envío, stock y pasarela simulada |
| | `ordenes`, `reportes`, `armado` | IVA y permisos de órdenes, estadísticas y compatibilidad |
| `utils/` | `validaciones`, `formato`, `recursos` | RUN, correo, contraseña, tarjeta (Luhn); formato de precios y fechas; rutas de imágenes |
| `pages/admin/` | `Resumen`, `Reportes`, `Criticos` | Dashboard, estadísticas por periodo y stock bajo |
| | `Productos`, `Categorias`, `Usuarios` + `Formulario*` | Mantenedores: listado, crear y editar |
| | `Usuario`, `Ordenes`, `Orden` | Ficha con historial, listado de órdenes y boleta |

### 3.5 Componentes

Funciones que reciben `props` y devuelven JSX con clases de Bootstrap.

| Grupo | Componente | Qué hace |
|---|---|---|
| Avisos | `Alerta` (`tipo`) | Aviso con `role="alert"`; `ZonaAviso`, en el mismo archivo, es una zona `aria-live` |
| | `EstadoVacio` | Mensaje cuando no hay nada que mostrar |
| | `Toasts` (`avisos`, `onCerrar`) | Confirmaciones del carrito abajo a la derecha |
| | `ModalConfirmacion` (`abierto`, `titulo`, `onConfirmar`, `onCancelar`) | Diálogo controlado por React, sin JS de Bootstrap. Enfoca «Cancelar»; Escape o clic en el fondo cierran sin confirmar |
| Formularios | `Campo` (`id`, `etiqueta`, `error`, `sugerencia`, `estado`, `como`) | Une etiqueta y control (`for`/`id`), muestra error y sugerencia, pone `aria-invalid`. Base de todos los formularios |
| | `CampoCorreo` | `Campo` de correo con `<datalist>` de dominios permitidos |
| | `SelectComuna` (`formulario`, `prefijo`) | Select de la comuna de despacho, con las que entrega `GET /comunas` ordenadas por nombre. No hay región: del despacho se encarga una empresa de logística |
| | `CajaBusqueda` | Búsqueda de un listado con conteo «Mostrando 3 de 10» en zona `aria-live` |
| | `FiltrosCatalogo` | Búsqueda, categoría, precios, orden y casillas. Texto y precios se aplican al enviar; el resto, al cambiar. Los criterios viven en la URL |
| Producto | `TarjetaProducto` (`producto`, `nivel`) | Imagen, nombre, categoría, precio y botón de añadir |
| | `RejillaProductos` | `row-cols-1 row-cols-sm-2 row-cols-lg-3`; sin productos muestra `EstadoVacio` |
| | `ImagenProducto`, `PrecioProducto`, `BotonAgregar` | Imagen o recuadro vacío; precio vigente con el de lista tachado (0 = «Gratis»); botón que llama a `agregar` y queda «Sin stock» si no hay |
| Compra | `ResumenPedido` | Productos, subtotal, envío («Según la entrega» si es `null`) y total |
| | `Boleta` | Comprobante simulado con IVA 19 % desglosado y botón para imprimir |
| | `TablaOrdenes` | Órdenes de la más reciente a la más antigua, con enlace a cada boleta |
| Panel | `Indicador`, `TablaBarras` | Cifra del resumen; tabla con barra proporcional (el valor siempre va también como texto) |
| Seguridad | `RutaProtegida` (`roles`) | Redirige a `/login` recordando el destino, o muestra «Acceso denegado» |
| `layout/` | `Layouts` | `LayoutTienda` y `LayoutAdmin`, con `<Outlet />` |
| | `Header`, `Nav`, `Aside`, `Footer` | Barra superior (cerrar sesión navega a `/` dentro de una transición); menú `navbar-expand-xl` con búsqueda y carrito; categorías; pie |
| | `AsideAdmin` | Menú del panel: solo renderiza las opciones del rol |

Patrones: composición (`RejillaProductos` → `TarjetaProducto` → `ImagenProducto`, `PrecioProducto`,
`BotonAgregar`), una responsabilidad por componente, casi todos sin estado propio (lo tienen
`FiltrosCatalogo`, `Nav` y `ModalConfirmacion`), estado global por contexto (`useCarrito`,
`useSesion`) y accesibilidad con `role="alert"`, `aria-live`, `aria-invalid` y etiquetas por `id`.

**Punto a mejorar:** `ResumenPedido`, `Boleta` y `TablaOrdenes` importan funciones de
`data/datos.js` en vez de recibir los datos por props o contexto. También leen de ahí `TarjetaProducto`
(nombre de la categoría), `RutaProtegida` (nombre del rol) y `SelectComuna` (las comunas).

### 3.6 Hooks

React: `useState` (valor que redibuja), `useEffect` (efectos fuera del render), `useContext`,
`useMemo`/`useCallback` y `useRef`. Propios, en `src/hooks/`:

| Hook | Qué encapsula |
|---|---|
| `useFormulario` | Valores, errores y validación; lo usan 8 formularios |
| `useCriterios` | Filtros del catálogo sincronizados con la URL |
| `useEliminacion` | Pedir confirmación y eliminar |
| `useTitulo` | Título de la pestaña |

Los hooks de contexto (`useSesion`, `useCarrito`, `useDatos`) están en `src/context/`. Solo se llaman
al nivel superior de un componente o hook (nunca en `if`, bucles ni funciones anidadas); lo revisa
`eslint-plugin-react-hooks`. Un hook se prueba aislado con `renderHook` (`hooks/useFormulario.test.js`).

## 4. Modelo de datos de la interfaz

El modelo de la base de datos del backend (la Figura 1 del Anexo 1, más `COMUNA` y `SESION`) está en [12.3](#123-base-de-datos).
Este es el modelo lógico de la interfaz: los nombres de campo que usan las páginas y `logic/`. La API guarda los
mismos datos con dos nombres distintos (`usuario` en vez de `cliente` y `detalles` en vez de
`ITEM_ORDEN`, ver [12.3](#123-base-de-datos)), y `services/adaptadores.js` los traduce. `"req"` = obligatorio.

```mermaid
erDiagram
  CATEGORIA ||--o{ PRODUCTO : clasifica
  PRODUCTO ||--o{ COMPATIBILIDAD : elegido
  PRODUCTO ||--o{ COMPATIBILIDAD : admisible
  COMUNA ||--o{ USUARIO : reside
  COMUNA ||--o{ ORDEN : despacho
  ROL ||--o{ USUARIO : perfila
  USUARIO |o--o{ ORDEN : realiza
  ORDEN ||--|{ ITEM_ORDEN : detalla
  PRODUCTO ||--o{ ITEM_ORDEN : figura
  PRODUCTO ||--o{ ITEM_CARRITO : figura

  CATEGORIA {
    string codigo PK
    string nombre "req"
    int orden "paso del asistente"
  }
  PRODUCTO {
    string sku PK
    string nombre "req"
    string descripcion
    number precio "req, >= 0"
    int descuento "0 a 90, vacio = sin oferta"
    int stock "req, >= 0"
    int stockCritico "vacio = sin alerta"
    string categoria FK "req"
    string imagen "ruta relativa a public/"
    string video "ruta o URL"
  }
  COMPATIBILIDAD {
    string producto PK, FK
    string admisible PK, FK
  }
  COMUNA {
    string codigo PK "nombre en minusculas y con guiones"
    string nombre "req"
  }
  ROL {
    string codigo PK "ADMIN, CLIENTE, LOGISTICA"
    string nombre "req"
  }
  USUARIO {
    string run PK
    string nombre "req"
    string apellidos "req"
    string correo "req"
    string contrasena "req"
    date fechaNacimiento
    string comuna FK "req"
    string direccion "req"
    string tipoUsuario FK "req"
  }
  ORDEN {
    string numero PK
    string cliente FK "RUN, vacio = invitado"
    date fecha "req"
    string nombre "req, comprador"
    string correo "req"
    string direccion "req"
    string comuna FK "req"
    string entrega "DOMICILIO o RETIRO"
    number costoEnvio "req, >= 0"
    string medioPago "Tarjeta terminada en NNNN"
  }
  ITEM_ORDEN {
    string orden PK, FK
    string producto PK, FK
    int cantidad "req, >= 1"
    number precioUnitario "req, precio vigente al comprar"
  }
  ITEM_CARRITO {
    int linea PK
    string producto FK "req"
    int cantidad "req, >= 1"
    string armado "null si es suelta"
  }
  BLOG {
    string slug PK
    string titulo "req"
    date fecha "req"
    string autor "req"
    string imagen "req"
    string resumen "req"
    string[] cuerpo "req, parrafos"
  }
```

| Datos                                                                    | Origen                      | Escritura                                                                |
|--------------------------------------------------------------------------|-----------------------------|--------------------------------------------------------------------------|
| `compatibilidad`, `roles`, `blogs`                                       | Constantes de `semillas.js` | Solo lectura                                                             |
| `comunas`                                                                | API REST (`GET /comunas`)   | Solo lectura (la API las carga de `comunas.csv`)                         |
| `productos`, `usuarios`, `categorias`, `ordenes`, `itemsOrden`           | API REST (`/api/v1`)        | Con `fetch` desde `data/datos.js`; la API valida y aplica las reglas      |
| Ítem carrito                                                             | —                           | `localStorage.carrito` (`context/carrito.js`, reglas en `logic/carrito.js`) |

- Las escrituras de `datos.js` son asíncronas: llaman a la API (que aplica las reglas de negocio) y devuelven
  `{ ok, registro, mensaje }`; con `ok` en `false` no cambian nada y `mensaje` es el del servidor.
- Claves: comuna `nunoa` (su nombre en minúsculas y con guiones); orden `ORD-2026-0001` (la numera la API, correlativo por
  año de la compra); armado `ARM-<Date.now() en base 36>`; RUN con DV, sin puntos ni guion. Fechas ISO.
- Los precios incluyen IVA (19 %). La orden guarda el precio vigente de cada ítem, porque el del
  producto puede cambiar después.
- Una orden de invitado tiene `cliente` vacío. La API no deja consultarla después (`GET /boletas` exige
  sesión), así que solo se ve justo después de comprar, en la misma pestaña (`sessionStorage.ultimaBoleta`).
  Las de una cuenta las ven su dueño y el personal (`logic/ordenes.js: puedeVerOrden`).
- `compatibilidad` se genera con `flatMap` desde `paresDeCompatibilidad` (SKU → SKU admisibles de
  la categoría siguiente). Armado no es una relación: es el valor `armado` que comparten las líneas
  de un grupo.
- No se almacenan derivados (total, subtotal, IVA, precio del armado).
- No hay región: solo se guarda la comuna, porque del despacho se encarga una empresa de logística que ya tiene
  esa información en su base de datos. Por eso `Comuna` no apunta a una región y el usuario no guarda ninguna.
- 3NF, salvo `Blog.cuerpo` (`string[]` por simplicidad; en una base real sería Párrafo).

## 5. Reglas de validación

Es en tiempo real (al escribir y al salir del campo), con el error junto al campo. Al enviar se
validan todos y se enfoca el primero inválido. Cada campo con formato muestra una sugerencia
(`form-text`) antes de cualquier error. Reglas en `utils/validaciones.js`, aplicadas por
`hooks/useFormulario.js`. La API vuelve a validar lo mismo (sección 11.5) y responde 400 con el error de
cada campo.

| Campo                            | Regla                                                                                      |
|----------------------------------|--------------------------------------------------------------------------------------------|
| RUN                              | Requerido, 7–9 caracteres sin puntos ni guion, DV módulo 11. Válido: `190110222`           |
| Correo                           | Requerido, ≤ 100, dominio `@duoc.cl`, `@profesor.duoc.cl` o `@gmail.com` (con `datalist`). Sin importar mayúsculas: se envía y se guarda en minúsculas |
| Contraseña                       | Requerida, 4–10, `type="password"`. Al cambiarla: actual, nueva y repetición; la nueva coincide y difiere de la actual. Al editar un usuario desde el panel es opcional: vacía conserva la actual |
| Nombre / apellidos               | Requeridos, ≤ 50 / ≤ 100                                                                   |
| Comuna                           | Requerida; se escoge de las que entrega `GET /comunas` (la API responde 404 con otra)      |
| Dirección                        | Requerida, ≤ 300                                                                           |
| Fecha de nacimiento              | Opcional                                                                                   |
| Contacto: nombre / comentario    | Requeridos, ≤ 100 / ≤ 500                                                                  |
| SKU                              | Requerido, ≥ 3, único                                                                      |
| Nombre / descripción de producto | Requerido ≤ 100 / opcional ≤ 500                                                           |
| Precio                           | Requerido, ≥ 0, hasta 10 dígitos enteros y 2 decimales; 0 = gratis                         |
| Descuento                        | Opcional, entero 0–90; vacío o 0 = sin oferta                                              |
| Stock / stock crítico            | Requerido / opcional; enteros ≥ 0                                                          |
| Categoría de producto            | Requerida (select). Imagen y video: opcionales (ruta o URL)                                |
| Código de categoría              | Requerido, 3–30, minúsculas, números y guiones; único. Nombre: requerido, ≤ 50            |
| Tarjeta                          | Requerida, 13–19 dígitos (admite espacios) con Luhn                                        |
| Vencimiento / código             | `MM/AA` no anterior al mes actual / 3 o 4 dígitos, `type="password"`                       |

## 6. Requisitos funcionales

El código cita los criterios como `RF-xx CAn`. RF-16 está retirado, RF-17 a RF-27 son de la
Entrega II y RF-28 es de la Entrega III. Los archivos van relativos a `src/` (los de RF-28, al repositorio).

**RF-01 Registrar usuario** · Cliente · `pages/Registro.jsx`, `utils/validaciones.js`
1. Sin un campo requerido no se envía y se marca cada faltante.
2. `190110222` se acepta; con puntos, guion o DV incorrecto (`19.011.022-3`) da «RUN inválido».
3. Un dominio no permitido (`juan@hotmail.com`) lista los aceptados; contraseña fuera de 4–10 da error.
4. La comuna se escoge de la lista que entrega la API (`GET /comunas`). No se superan los máximos.
5. Un formulario válido agrega el usuario como Cliente y confirma. RUN o correo repetidos se rechazan.

**RF-02 Iniciar sesión** · todos · `pages/Login.jsx`, `context/SesionProvider.jsx`
1. Con credenciales válidas redirige a `?destino=` (solo rutas del mismo sitio) o según el rol:
   Cliente → tienda; Administrador → panel; Logístico → RF-12.
2. Dominio inválido o contraseña fuera de 4–10 da error. Sin coincidencia: «correo o contraseña
   incorrectos».
3. La sesión se guarda en `sessionStorage`: se mantiene al recargar la página y termina al cerrar
   sesión o la pestaña.

**RF-03 Catálogo** · Cliente · `pages/Inicio.jsx`, `pages/Productos.jsx`, `components/RejillaProductos.jsx`, `components/TarjetaProducto.jsx`
Una tarjeta (imagen, nombre, categoría, precio en CLP) por producto, generada desde los datos. Sin
productos aparece un aviso.

**RF-04 Detalle de producto** · Cliente · `pages/Producto.jsx`
Muestra imagen, nombre, precio, descripción, categoría, stock y «Añadir al carrito». Un SKU
inexistente muestra «producto no encontrado». Si hay `video` se embebe; si no, no queda contenedor vacío.

**RF-05 Agregar al carrito** · Cliente · `components/BotonAgregar.jsx`, `context/CarritoProvider.jsx`, `logic/carrito.js`
Invariante: las unidades de un SKU en el carrito (sueltas y armados) nunca superan su `stock`.
1. Añadir suma 1, persiste en `localStorage` y confirma visualmente; un SKU presente incrementa su línea.
2. Con `stock` 0 el botón queda «Sin stock». Si se excede, se rechaza con las unidades disponibles
   (con stock 2, la 3.ª se rechaza).

**RF-06 Gestionar carrito** · Cliente · `pages/Carrito.jsx`, `logic/carrito.js`
1. Cada línea muestra imagen, nombre, precio unitario, cantidad y subtotal; eliminar o cambiar la
   cantidad recalcula el total sin recargar.
2. Mínimo 1; máximo el stock menos las otras líneas del mismo SKU (un valor mayor se ajusta con mensaje).
3. Persiste tras recargar; si el stock bajó, se ajusta y la línea sin unidades se quita.
4. Vacío: mensaje, total 0 y «Ir a pagar» deshabilitado.

**RF-07 Asistente de armado** · Cliente · `pages/Armado.jsx`, `logic/armado.js`, `logic/carrito.js`
Orden: CPU → placa → RAM → almacenamiento → fuente → gabinete → refrigeración → GPU →
periféricos. Modos *completo* y *módulos*. El filtrado sale de la tabla estática `Compatibilidad`.
1. Una categoría a la vez; la siguiente lista solo los admisibles del componente elegido.
2. En módulos se pueden omitir categorías y finalizar antes (la opción marcada cuenta aunque no se
   haya pulsado «Continuar»); en completo, recorrer todo agrega el conjunto.
3. En el carrito el armado es un grupo con detalle y precio igual a la suma.
4. Un componente sin stock aparece «sin stock» y no se elige; si al finalizar falta stock (RF-05)
   no se agrega y se nombran los faltantes.

**RF-08 Contacto** · Cliente · `pages/Contacto.jsx`
Campos vacíos o dominio no permitido dan error por campo; nombre ≤ 100 y comentario ≤ 500. Un
formulario válido muestra éxito y limpia los campos.

**RF-09 Blogs** · Cliente · `pages/Blogs.jsx`, `pages/Blog.jsx`
Listado con imagen, título y descripción corta; detalle con descripción larga (≥ 2 artículos navegables).

**RF-10 Mantenedor de Productos** · Administrador · `pages/admin/Productos.jsx`, `pages/admin/FormularioProducto.jsx`
1. Listado con crear, editar, eliminar y búsqueda por código, nombre o categoría.
2. Se rechazan SKU < 3 caracteres, con caracteres fuera de letras, números, guiones y guiones bajos, o repetido, precio < 0, descuento fuera de 0–90 o decimal, stock
   negativo o decimal, y producto sin categoría. El precio admite 0 y hasta 2 decimales (10 dígitos enteros).
3. Si `stock` ≤ `stockCritico`, el listado alerta. El `video` vacío no bloquea el guardado.
4. Eliminar pide confirmación. Un producto que figura en alguna orden no se elimina (la API responde 409),
   así la boleta conserva su detalle; si se elimina uno sin órdenes, el carrito descarta su línea.

**RF-11 Mantenedor de Usuarios** · Administrador · `pages/admin/Usuarios.jsx`, `pages/admin/Usuario.jsx`, `pages/admin/FormularioUsuario.jsx`
1. Buscar, crear, editar y eliminar, con las validaciones de RF-01; RUN o correo repetidos se rechazan.
   Al editar, la contraseña es opcional: si queda vacía se conserva la actual (la API nunca la entrega).
2. El select de tipo ofrece Administrador, Cliente y Administrador logístico (no existe en el registro público).
   En la propia cuenta queda deshabilitado: nadie se cambia el rol a sí mismo (la API también lo rechaza).
3. La ficha `/admin/usuarios/:run` muestra sus datos, sin contraseña, y su historial con enlace a cada boleta.
4. Eliminar pide confirmación y se rechaza con la cuenta en sesión o con un usuario con órdenes, tanto en
   la interfaz como en la API (409).

**RF-12 Productos, críticos y órdenes en lectura** · Logístico · `pages/admin/Productos.jsx`, `Criticos.jsx`, `Ordenes.jsx`, `Orden.jsx`
Productos sin crear, editar ni eliminar. Órdenes con cliente, fecha, productos y total, búsqueda por
número, cliente, correo o producto, y detalle en solo lectura. Ve los críticos (RF-26) y su perfil (RF-23).

**RF-13 Cerrar sesión** · todos · `components/layout/Header.jsx`, `context/SesionProvider.jsx`
Visible en toda vista con sesión; borra `sessionStorage.sesion`, redirige a la tienda y avisa a la API
(`POST /auth/logout`) para que revoque la sesión; si ese aviso falla, igual se cierra la sesión local. No borra el
`carrito`: pertenece al navegador, no al usuario.

**RF-14 Navegación** · Cliente · `components/layout/Nav.jsx`, `Aside.jsx`, `Footer.jsx`
Cada enlace del menú (Inicio, Productos, Categorías, Ofertas, Armar mi PC, Blogs, Nosotros, Contacto)
y el logo llevan a su vista. El contador del carrito se actualiza. Cada categoría de la barra lateral
lleva a `/productos?categoria=…` y la búsqueda del menú al catálogo (RF-17).

**RF-15 Nosotros** · Cliente · `pages/Nosotros.jsx`
Describe la empresa y presenta a sus desarrolladores.

**RF-17 Buscar y filtrar el catálogo** · Cliente · `pages/Productos.jsx`, `components/FiltrosCatalogo.jsx`, `hooks/useCriterios.js`, `logic/catalogo.js`, `logic/busqueda.js`
1. La búsqueda ignora mayúsculas y tildes y exige cada palabra en nombre, SKU, descripción o categoría.
2. Filtra por categoría, precio mínimo y máximo (sobre el vigente), solo ofertas y solo con stock;
   ordena por catálogo, precio, nombre o mayor descuento.
3. Los criterios viajan en la URL (`?q=&categoria=&min=&max=&oferta=1&stock=1&orden=`): el enlace se
   comparte, Atrás recupera el filtro y un valor inválido se ignora.
4. Texto y precios se aplican al enviar; el resto, al cambiar. «Limpiar filtros» los borra. Un mínimo
   mayor que el máximo se avisa; sin coincidencias hay un mensaje.

**RF-18 Ofertas y precio vigente** · Cliente · `pages/Ofertas.jsx`, `logic/precios.js`, `components/PrecioProducto.jsx`
1. Un producto con `descuento` > 0 (entero, máx. 90) está en oferta; el vigente es el de lista menos
   el descuento, redondeado a pesos. Carrito, pago, órdenes y reportes usan siempre el vigente.
2. `Ofertas` lista solo las ofertas, de mayor a menor descuento, con los filtros de RF-17; sin ellas
   avisa y enlaza al catálogo.

**RF-19 Productos por categoría** · Cliente · `pages/Categorias.jsx`, `components/layout/Aside.jsx`
Agrupa los productos por categoría (los tres primeros y «Ver los N productos»); una categoría vacía
avisa. `/productos?categoria=…` titula la lista; un código inexistente se ignora.

**RF-20 Pagar la compra** · Cliente · `pages/Checkout.jsx`, `logic/checkout.js`, `components/ResumenPedido.jsx`
1. Carrito vacío: avisa y no muestra el formulario. Se compra sin sesión; con sesión los datos de
   envío se completan y se pueden cambiar.
2. Nombre, apellidos, correo, comuna y dirección son requeridos.
3. Entrega a domicilio ($4.990, gratis desde $200.000 en productos) o retiro (gratis); al elegir se
   recalculan envío, total y botón.
4. La tarjeta se valida (Luhn, vencimiento, código) y se agrupa de a cuatro; nunca se guarda. Un
   pedido de $0 no pide tarjeta y el botón dice «Confirmar pedido».
5. Antes de cobrar se revisa el stock; si falta, no se cobra y se nombran los productos.

**RF-21 Confirmar o rechazar el pago** · Cliente · `pages/PagoCorrecto.jsx`, `pages/PagoError.jsx`, `logic/pago.js`
1. Simulado: las tarjetas de la sección 1 aprueban o rechazan; cualquier otro número válido aprueba.
2. Aprobado: se crea la orden (RF-22), se vacía el carrito y `/pago/correcto/:numero` muestra la boleta.
3. Rechazado: `/pago/error` muestra motivo y resumen; no hay cobro y el stock y el carrito no cambian.
   «Reintentar el pago» vuelve al checkout con los datos de envío (sin la tarjeta).
4. La confirmación solo la ve quien puede ver esa orden; si no, «Orden no encontrada».

**RF-22 Registrar la orden y mostrar la boleta** · Cliente, Administrador, Logístico · `data/datos.js (crearOrden)`, `logic/ordenes.js`, `components/Boleta.jsx`; en el backend, `BoletaService`
1. Cada compra aprobada crea una orden `ORD-AAAA-NNNN` con comprador, entrega, envío, medio de pago
   y un ítem por producto con su precio vigente, y descuenta el stock. La API la valida entera antes de
   escribir, en una sola transacción: si algo falla no cambia nada.
2. La boleta muestra comprador (RUN o invitado), entrega, pago, detalle, subtotal, envío y total con
   IVA desglosado (neto + 19 %). Es simulada y se puede imprimir.
3. Una orden conserva su detalle: un producto que figura en ella no se puede eliminar (RF-10).

**RF-23 Gestionar mi perfil** · todos con sesión · `pages/Perfil.jsx`
1. RUN y tipo no se editan. Se editan nombre, apellidos, correo, fecha de nacimiento, comuna
   y dirección con las validaciones de RF-01; un correo de otra cuenta se rechaza.
2. Al guardar, el saludo del encabezado se actualiza. El cambio de contraseña se rechaza si la
   actual es incorrecta, si no coinciden o si la nueva es igual a la actual.
3. Administrador y logístico lo ven en `/admin/perfil`.

**RF-24 Historial de compras** · Cliente · `pages/MisCompras.jsx`, `pages/MiCompra.jsx`, `components/TablaOrdenes.jsx`
`/mis-compras` exige sesión de Cliente o Administrador (`context/sesion.js: ROLES_CON_COMPRAS`; Logística
recibe «Acceso denegado» y no ve el enlace) y lista las compras (número, fecha, productos, total), con cantidad y
gasto total; sin compras enlaza al catálogo. `/mis-compras/:numero` muestra la boleta propia; la de
otra cuenta o de un invitado da «Orden no encontrada».

**RF-25 Mantenedor de Categorías** · Administrador · `pages/admin/Categorias.jsx`, `pages/admin/FormularioCategoria.jsx`
1. Listado con código, nombre, paso del asistente y número de productos; crear, editar y eliminar.
2. Código único de 3–30 (minúsculas, números, guiones) que no cambia al editar; nombre ≤ 50.
3. Las nuevas aparecen en catálogo, filtros y ficha, pero no en el asistente. La API tampoco recibe el paso
   del asistente (`orden`): una nueva no tiene y una editada conserva el suyo.
4. Eliminar pide confirmación y se rechaza si es un paso del asistente o tiene productos (la interfaz
   avisa sin llamar a la API, y la API también lo comprueba: 409).

**RF-26 Productos críticos** · Administrador, Logístico · `pages/admin/Criticos.jsx`, `logic/stock.js`
Lista los de `stock` ≤ `stockCritico`: primero los agotados, luego mayor faltante y por SKU. Cada fila
muestra stock, umbral, faltante y estado. El Administrador repone desde la ficha; el logístico solo lee.

**RF-27 Reportes** · Administrador · `pages/admin/Reportes.jsx`, `logic/reportes.js`
Periodo con fechas inclusivas (rango invertido se avisa). Resume órdenes, ingresos (con IVA), envíos,
unidades y ticket promedio; ventas por mes y categoría; top 5 de productos y de clientes (un
invitado se agrupa por correo); inventario valorizado a precio de lista y productos críticos.

**RF-28 API REST** · todos · `backend/src/main/java/cl/duoc/ensamblame/controller/`, `config/OpenApiConfig`
1. Las rutas cuelgan de `/api/v1/`. Categorías, productos y usuarios tienen lectura, creación, edición y
   eliminación; las boletas solo se registran y se consultan.
2. Cada ruta exige el rol que le corresponde y todos los errores comparten un formato.
3. Swagger UI y la especificación OpenAPI documentan cada operación con su rol y sus respuestas
   ([11.4](#114-endpoints)).

## 7. Requisitos no funcionales

**RNF-01 Rendimiento** · `vite.config.js`, `main.jsx`: cada vista carga en < 2 s con `npm run dev` o
`preview`; el empaquetado pesa 439 kB de JS (127 kB comprimido) y 242 kB de CSS (34 kB). Las únicas
peticiones a otro origen son las de la API (`VITE_API_URL`, autorizadas por CORS): el catálogo se pide una
vez al abrir la app y cambiar de vista no recarga la página.

**RNF-02 Seguridad** · `components/RutaProtegida.jsx`, `utils/validaciones.js`
1. Una URL de admin sin sesión lleva al login; con rol Cliente o tras el logout se deniega. El
   logístico ve en el menú solo Productos, Críticos, Órdenes y Mi perfil (las demás opciones no
   existen en el DOM, y el encabezado no le muestra «Mis compras») y si abre por URL un formulario de
   crear o editar, o `/mis-compras`, se deniega sin renderizarlo.
   La API vuelve a comprobar el rol del token en cada ruta (401 o 403, sección 12.5).
2. Las contraseñas y el código de la tarjeta usan `type="password"`; un valor inválido da error antes
   de enviar, y RUN, correo y contraseña muestran sugerencia de formato.
3. Tras iniciar sesión solo se respeta un destino del mismo sitio. Se resuelve como lo haría el
   navegador (`context/sesion.js: destinoSeguro`), así que `/\otro.com` o `/<tab>/otro.com`, que parecen
   rutas pero llevan a otro sitio, se ignoran.

**RNF-03 Fiabilidad** · `context/`, `services/api.js`
Sin errores de JS en consola. Un error de validación no impide navegar. Un `carrito` o una sesión
corruptos se descartan (carrito vacío y sin sesión). Si el almacenamiento está bloqueado o lleno, el
error queda en consola y la aplicación sigue usable. Si la API no responde, la tienda muestra «No pudimos
cargar la tienda» con «Reintentar». Una sesión cuyo token ya no se puede renovar se cierra sin bloquear el
catálogo: la lectura se repite sin token.

**RNF-04 Disponibilidad** · hosting: sitio accesible por su URL pública sin credenciales.

**RNF-05 Mantenibilidad** · `components/`, `hooks/`, `logic/`, `eslint.config.js`
1. Un componente, una responsabilidad, con datos por props; reglas de negocio en `logic/` y `utils/`.
2. Una única hoja propia sin `style=""`; un cambio en encabezado, menú o pie se hace en un archivo.
3. HTML semántico (`header`/`nav`/`main`/`section`/`article`/`footer`), un `<h1>` por vista, cada
   control con `<label for>` y su `autocomplete`.
4. `npm run lint` termina sin errores.

**RNF-06 Portabilidad** · `package.json`, `vite.config.js`: funciona en Chrome, Firefox y Edge
actuales con `npm run dev` o desde `dist/`; la página no se desplaza horizontalmente en escritorio,
tablet ni móvil (las tablas anchas se desplazan dentro de su recuadro).

**RNF-07 Repositorio**: GitHub público sin credenciales, commits descriptivos en español (los más antiguos
son más escuetos), README con la ejecución local ([§1](#1-ejecución)), `.zip` armado desde el último commit
(`entregables/comprimir.sh`, que se vuelve a correr tras el último cambio) y autoría individual autorizada por el docente.

**RNF-08 Interfaces** · `components/layout/`, `pages/Inicio.jsx`, `pages/admin/Resumen.jsx`
Toda vista pública tiene menú superior (logo, enlaces, búsqueda y carrito con contador) y pie
(nombre, enlaces, contacto y año). En el inicio, el hero va antes del listado y el video después.
Catálogo, ofertas, armado y carrito llevan la barra de categorías. El home del panel muestra
indicadores (productos, críticos, usuarios, órdenes) y accesos a cada mantenedor.

**RNF-09 Calidad y pruebas** · `src/**/*.test.js(x)`, `vite.config.js`
885 pruebas en 90 archivos (Vitest y Testing Library, junto al archivo que prueban) que cubren
renderizado, props, estado y eventos, con mocks (`vi.fn`, `vi.spyOn`, `vi.mock`). `npm run coverage`
llega al 99 % de las sentencias de `src/` (excluye `main.jsx`, `semillas.js`, `creditos.js` y `testing/`).

## 8. Fuera de alcance

- Persistir el carrito entre dispositivos: sigue en `localStorage` del navegador.
- Pasarela de pago real y estados del pedido (preparación, despacho, entrega).
- Recuperación de contraseña y verificación de correo.
- Guardar o enviar los mensajes del formulario de contacto (RF-08): la interfaz solo los valida y confirma.
- Motor de compatibilidad real (socket, tipo de RAM, formato, potencia).
- Pruebas de extremo a extremo automatizadas (Playwright o Cypress): se hicieron a mano en Chrome
  ([10](#pruebas-de-extremo-a-extremo-manuales)).

## 9. Desviaciones respecto del Anexo 1

Evaluación 1:

- `contrasena` en Usuario (requerida); correo de contacto requerido; la comuna es requerida y no se captura la
  región (ver Evaluación 3).
- `video` en Producto y `numero` como PK de Orden (detalle navegable).
- El rol «Vendedor» pasa a llamarse «Administrador logístico».

Evaluación 2:

- Vitest en lugar de Jasmine y Karma, como indicó el docente.
- `descuento` en Producto (RF-18) y Orden ampliada con comprador y entrega para la boleta (RF-22).
- Precios con IVA; la boleta desglosa neto y 19 %.
- Se suman al panel los mantenedores de categorías, los críticos y los reportes.
- El sitio de la Entrega I (HTML, CSS y JS sin framework) se eliminó (commit `743fd63`, el historial
  sigue en git). Auditoría del 26-10-2026: todo lo que hacía existe en React, sin brechas.

Evaluación 3:

- Un producto que figura en una boleta ya no se elimina (409). Antes la orden conservaba su detalle aunque
  el producto se borrara; ahora la base exige la relación.
- La boleta de un invitado solo se ve justo después de comprar, en la misma pestaña: la API no la entrega
  sin sesión.
- El rol «Vendedor» del enunciado es `LOGISTICA` («Administrador logístico») en la API y en la interfaz.
  El enunciado le da la lista y el detalle de productos y de órdenes, y pide que los demás accesos no
  aparezcan. Logística ve además dos opciones: «Críticos», que es la misma lista de productos filtrada por
  stock (RF-26), y «Mi perfil», para editar su propia cuenta (RF-23). El detalle de un producto es su
  ficha de la tienda, enlazada desde el listado del panel. No ve «Mis compras» (ni el enlace ni la ruta):
  un historial de compras propio no es parte de su rol.
- La base tiene dos tablas más que las cinco de la Figura 1. La primera es `comunas` (`codigo`, `nombre`), a la que apuntan
  `usuarios.comuna_codigo` y `boletas.comuna_codigo` con clave foránea, así que una comuna inexistente se
  rechaza con 404. No existe una tabla de regiones ni una columna `region`, y la API no la recibe ni la
  entrega: del despacho se encarga una empresa de logística que ya tiene esa información en su base de datos,
  así que al sistema le basta con guardar la comuna. El código de la comuna es su nombre en minúsculas y con
  guiones (`nunoa`, `padre-las-casas`), no uno con la región incrustada. La interfaz las pide a `GET /comunas`
  y muestra un único select «Comuna». Con esto el modelo cumple 3NF: antes, `usuarios.region` se deducía de la
  comuna.
- La segunda es `sesiones` (`id`, `usuario_run`, `jti_actual`, `expira_en`): una fila por inicio de sesión, con el
  identificador del único token de renovación que sirve. Un JWT sin estado no se puede rotar ni revocar, y las dos
  cosas (sección 12.5) exigen que el servidor recuerde algo. No guarda el token, solo su identificador, y la clave
  foránea a `usuarios` borra en cascada, así que eliminar una cuenta con sesiones abiertas no falla.
- El motor es **MariaDB 11.8** y no MySQL, que es el que lista el Anexo 1 («MySQL, Oracle cloud o Firebase»). Se eligió porque MySQL
  ya no se encuentra en desarrollo continuo, mientras que MariaDB sí lo tiene (la 11.8 es una versión LTS). Es el fork compatible con
  MySQL (mismo protocolo y mismo cliente), todo el acceso va por JPA sin SQL propio y tiene imagen oficial de Docker (`database/`). Lo
  único que depende del motor es la resolución de las compras simultáneas: MariaDB 11.8 aísla por instantánea y falla con «Record has
  changed since last read»; la API reconoce ese choque (`ConflictoDeConcurrencia`, junto con bloqueos, interbloqueos y claves
  repetidas), repite la compra y, si persiste, responde 409 (sección 12.3). El proyecto se probó solo con MariaDB, no con MySQL; el docente permite
  usar MariaDB.
- El Anexo 1 pide un repositorio de GitHub para el frontend y otro para el backend; el proyecto es **un único repositorio** con las
  carpetas `frontend/` y `backend/` (más `database/` y `entregables/`), y el docente lo permite. Los dos `.zip` se arman igual, uno por carpeta.
- La base se recrea en cada arranque (`ddl-auto: create-drop`): las tablas se crean al iniciar la API, se
  eliminan al detenerla normalmente y `CargaInicial` vuelve a cargar los datos de ejemplo. Es un entorno de
  pruebas: los datos, incluidas las compras de una demo, no sobreviven a un reinicio, no hay migraciones y con
  la API detenida la base queda sin tablas. Si la API se cae sin cerrarse, las tablas quedan, pero el siguiente
  arranque las recrea igual.
- La compatibilidad del asistente, los roles y los blogs siguen en `src/data/semillas.js`. Por eso un producto creado desde el panel no
  tiene compatibilidad: solo aparece si su categoría es el primer paso o si se omitió el paso anterior, y si
  se elige, el paso siguiente queda vacío y el asistente avisa que hay que volver o omitirlo.
- La tienda usa el catálogo que carga el backend (`CargaInicial`: 9 categorías y un producto por categoría),
  no el de `semillas.js`, que queda solo para la API simulada de las pruebas.

## 10. Pruebas

```
npm run test:run   # todas las pruebas, una pasada
npm test           # modo watch
npm run coverage   # tabla en consola + coverage/index.html
```

Las pruebas viven junto al archivo que prueban (`components/Campo.jsx` → `Campo.test.jsx`).
`src/testUtils.jsx` monta una vista con los proveedores de `App.jsx` dentro de un `MemoryRouter` y
`src/setupTests.js` carga `jest-dom` y, antes de cada prueba, deja lista la **API falsa** de
`src/testing/apiFalsa.js`: un `fetch` simulado con los mismos endpoints, permisos y errores que el backend
(tokens `ROL:RUN`, 401/403/409, stock, boletas por cuenta), sembrado con `semillas.js`. Así las pruebas de las
páginas recorren el camino real (servicios, adaptadores y cliente HTTP) sin red ni backend. `Checkout.mocks.test.jsx` y `Blogs.vacio.test.jsx` usan
`vi.mock` para la pasarela de pago y la lista de blogs.

| Grupo                                    | Archivos | Pruebas |
|------------------------------------------|---------:|--------:|
| Lógica y utilidades (`logic/`, `utils/`) |       13 |     225 |
| Datos, servicios, contextos y hooks      |       12 |     163 |
| Componentes (incluido `layout/`)         |       27 |     149 |
| Páginas, panel y flujos                  |       36 |     307 |
| Casos límite (`ramas*.test.jsx`)         |        2 |      41 |
| **Total**                                |   **90** | **885** |

Todas en verde. Cobertura de `src/`: 99,4 % de sentencias, 98,2 % de ramas, 100 % de funciones y 99,8 % de
líneas (se excluyen `main.jsx`, `semillas.js`, `creditos.js` y `testing/`). Las 232 pruebas del backend
(JUnit 5 y Mockito) son aparte: `cd backend && mvn test` (sección 11.5).

### Pruebas de extremo a extremo (manuales)

Hechas el 07-11-2026 en Chrome, con el backend en H2 en memoria (`mvn spring-boot:run` con el classpath de
pruebas y la URL `jdbc:h2:mem`, así no se toca la base real) y `npm run dev` apuntando a él con
`VITE_API_URL`. Cada flujo se comprobó en la interfaz y en la respuesta de la API.

| Flujo | Resultado |
|---|---|
| Compra de un cliente con despacho | Boleta a nombre de su RUN, stock descontado y visible en «Mis compras» (solo las suyas) |
| Compra de un invitado y recarga de la confirmación | La boleta se sigue viendo tras recargar (`ultimaBoleta`) |
| Tarjeta rechazada (`4000 0000 0000 0002`) | Sin boleta y con el carrito intacto |
| Retiro en tienda | Envío gratis en la boleta |
| Registro | RUN repetido → 409 con mensaje; cuenta nueva y login con ella |
| Perfil | Cambiar el correo mantiene la sesión al recargar (el correo anterior da 401); contraseña actual incorrecta → error; la nueva funciona y la anterior da 401 |
| Panel del administrador | Producto: errores por campo (400), SKU repetido (409), crear y editar. Producto con boletas → 409. Categorías: crear, editar y eliminar. Usuarios: crear y editar (al editar se exigía contraseña nueva; desde el 19-11-2026 es opcional, RF-11) |
| Logística (`bodega@duoc.cl`) | Productos y órdenes solo en lectura, sin Usuarios en el menú |
| Cliente en `/admin` | «Acceso denegado» |
| Token de acceso vencido | Se renueva solo y la vista sigue funcionando |
| Sesión vencida con la tienda abierta, y se entra desde `/login` | Con las credenciales correctas inicia sesión (el cliente no manda el token a `/auth`) |
| Backend detenido | «No pudimos cargar la tienda»; «Reintentar» se recupera al volver la API |
| Docker (`:8081` → `:8080`) | La web compilada llama a la API sin errores de CORS |

No se probó la tarjeta de fondos insuficientes (`4000 0000 0000 9995`), que sigue el mismo camino que la
rechazada. Las reglas agregadas en las auditorías (secciones 12.9 y 12.10) se comprobaron con `curl` contra la misma
API.

### Diseño responsivo

Revisado a mano el 28-10-2026 en Chrome con `npm run dev` (RNF-06 criterio 3). Cada ruta se cargó
en un `iframe` de 375, 768 y 1280 px, con datos de la semilla, el carrito con dos productos y sesión
de administrador (o de cliente en las rutas de cuenta), y se comprobó
`document.documentElement.scrollWidth <= anchoDeLaVentana`. La medición se validó con un elemento
de 600 px en una página de 375 px, que detectó.

Resultado: 19 rutas de la tienda, 16 del panel y 6 de cuenta, **sin desborde** en los tres anchos;
no hizo falta cambiar estilos. Límites: no hay prueba automatizada (jsdom no calcula el diseño),
solo se midió el ancho (no tamaños de letra ni comodidad al tocar) y Firefox y Edge no se midieron.
Si cambia `style.css` o el marcado, conviene repetir la revisión.

## 11. Backend (API REST)

API REST con **Spring Boot 4.1.2**, **Java 21** y **MariaDB** en Docker, para categorías, productos,
usuarios y boletas. El frontend la usa desde la Evaluación 3 (sección 12.8). CORS admite por defecto
`http://localhost:8081` (frontend en Docker) y `http://localhost:5173` (Vite), tanto con Docker como con
`mvn spring-boot:run`; se cambian con `app.cors.origen` en `application.yml` o con la variable `APP_CORS_ORIGEN`
(`CORS_ORIGEN` en los `.env`). Cualquier otro origen recibe 403, también `http://127.0.0.1:5173`: para el
navegador es distinto de `localhost`.
La API se documenta con Swagger (sección 11.4). El estado de la Evaluación 3 y de sus documentos está en la [sección 12](#12-evaluación-3-estado-y-entregables).

### 11.1 Requisitos

- Docker con Docker Compose (el usuario debe estar en el grupo `docker`). Es lo único necesario para
  levantar las tres partes: las imágenes compilan dentro de Docker, con Maven y JDK 21 (backend) y
  Node 22 (frontend) incluidos.
- JDK 21 y Maven 3.9 solo si se quiere ejecutar el backend fuera de Docker (`mvn spring-boot:run`, `mvn test`).

### 11.2 Cómo ejecutarlo

Cada parte tiene su propio `docker-compose.yml` y son independientes: sin redes compartidas ni
`container_name`, y con un nombre de proyecto fijo (`ensamblame-database`, `-backend` y `-frontend`),
así que no chocan entre sí ni con otros proyectos de la máquina y se pueden levantar en cualquier
orden. El backend llega a la base por el host (`host.docker.internal` y el puerto que publica
`database/`). Si arranca antes que la base, Spring no espera: la conexión falla y la API termina con error; Docker la reinicia
(`restart: unless-stopped`) hasta que la base responde. Con el `docker-compose.yml` de la raíz ni siquiera arranca hasta que la
base está sana (`depends_on` con `service_healthy`).

| Carpeta | Qué levanta | Comando | URL / puerto por defecto | Variable |
|---|---|---|---|---|
| `database/` | MariaDB 11.8 | `docker compose up -d` | `localhost:3307` | `DB_PORT` |
| `backend/` | API Spring Boot (`Dockerfile` propio) | `docker compose up -d --build` | http://localhost:8080 (Swagger UI en `/swagger-ui.html`) | `API_PORT` |
| `frontend/` | React compilado y servido con nginx | `docker compose up -d --build` | http://localhost:8081 | `WEB_PORT`, `VITE_API_URL` |

**Todo junto.** El `docker-compose.yml` de la raíz levanta las tres partes con un solo comando:
`docker compose up -d --build` (tienda en http://localhost:8081). Cada servicio reutiliza (`extends`) el
archivo de su carpeta, así que la imagen, los puertos y los healthcheck no se repiten. Lo que agrega es lo
que une las partes: una red interna en la que el backend llega a la base por su nombre de servicio
(`mariadb:3306`, sin pasar por el host) y un orden de arranque con `depends_on`. La API espera a que la base
esté «healthy» y la tienda espera a la API. `docker compose ps` muestra el estado de los tres servicios y
`docker compose down` los detiene. Las variables se cambian en un `.env` en la raíz (ver `.env.example`):
los `.env` de cada carpeta solo se usan al levantar esa parte sola. Se usa uno de los dos modos, no ambos a
la vez, porque publican los mismos puertos. El volumen de la base es otro (`ensamblame_mariadb_data`), así
que los datos no se comparten con los de `database/` levantada sola.

Los puertos son poco comunes a propósito (la base usa 3307 y no 3306). Para cambiar un puerto o una
credencial, se copia el `.env.example` de la carpeta como `.env` (no se versiona). Si se cambia
`DB_PORT`, `DB_NAME`, `DB_USER` o `DB_PASSWORD`, el mismo valor va en el `.env` de `database/` y en el de
`backend/`; `CORS_ORIGEN` (en `backend/`) debe incluir la URL del frontend. `SWAGGER_ENABLED=false` apaga la documentación.
`API_TZ` (por defecto `America/Santiago`) es la zona horaria de la API: fija la fecha y el correlativo de cada
boleta. Sin ella, el contenedor usaría UTC y una compra hecha después de las 21:00 quedaría con la fecha del
día siguiente.

Para desarrollar sin contenedor de la API: `docker compose up -d` en `database/` (espera a que quede
«healthy» con `docker compose ps`), luego `mvn spring-boot:run` y `mvn test` en `backend/` (las
pruebas no necesitan la base). `docker compose down` detiene cada servicio; en `database/`, `down -v`
borra además el volumen. Los `.sql` o `.sh` de `database/init/` se ejecutan una sola vez, al crear la
base con el volumen vacío; hoy la carpeta está vacía a propósito, porque el esquema y sus restricciones salen de
las entidades (sección 12.3).

En cada arranque la API recrea las tablas (JPA, `ddl-auto: create-drop`) y `CargaInicial` carga las 78 comunas
(de `src/main/resources/comunas.csv`), 9 categorías, 9 productos, 3 usuarios de ejemplo (los de la sección 1)
y 3 boletas. Los datos no persisten: al detener la API las tablas se eliminan, así que el volumen de la base
solo guarda el motor, no los datos (ver la sección 9).

La conexión está en `src/main/resources/application.yml` y cada valor se cambia con `DB_HOST`,
`DB_PORT`, `DB_NAME`, `DB_USER` o `DB_PASSWORD`. Los valores por defecto son los de desarrollo de
`database/docker-compose.yml` (con `docker compose`, el backend usa `DB_HOST=host.docker.internal`).
**No sirven para producción.**

### 11.3 Arquitectura (MVC)

```
cliente ──JSON──▶ controller ──▶ service ──▶ repository ──▶ MariaDB
                     │              │            │
                 dto/request    dto/response   model (entidades JPA)
```

| Paquete (`cl.duoc.ensamblame`) | Qué hace |
|---|---|
| `model` | Entidades JPA: `Categoria`, `Producto`, `Comuna`, `Usuario`, `Boleta` y `DetalleBoleta` (clave compuesta `DetalleBoletaId`), y los enum `TipoUsuario` y `TipoEntrega` |
| `repository` | Interfaces `JpaRepository`: Spring genera las consultas |
| `controller` | Recibe la petición, valida el `Request` (`@Valid`) y devuelve un `ResponseEntity` |
| `dto.request` / `dto.response` | JSON de entrada y salida; las entidades nunca se exponen |
| `service` | Reglas de negocio (duplicados, categoría con productos…) y paso de entidad a DTO |
| `exception` | `ResponseEntityHandler` convierte cada excepción en una respuesta de error |
| `config` | `CorsConfig`, `SeguridadConfig` (reglas de acceso, BCrypt y autenticación), `OpenApiConfig` (Swagger) y `CargaInicial` |
| `security` | `JwtService` (genera y verifica los tokens), `JwtAuthFilter` (lee el token de cada petición), `UsuarioDetailsService` y los manejadores de 401 y 403 |
| `util` | `ValidadorRun`: dígito verificador del RUN (módulo 11) |

### 11.4 Endpoints

| Recurso | Método y ruta | Respuesta | Quién |
|---|---|---|---|
| Auth | `POST /api/v1/auth/login`, `POST /api/v1/auth/refresh` | 200 con los tokens (401 si no sirven, o si el de renovación ya se usó) | Pública |
| | `POST /api/v1/auth/logout` | 204 sin cuerpo; revoca la sesión del token de renovación (204 también si ya no servía) | Pública |
| | `POST /api/v1/auth/registro` | 201 con el usuario, siempre Cliente (404 si la comuna no existe, 409 si el RUN o el correo existen) | Pública |
| Comunas | `GET /api/v1/comunas` | 200 con las 78 comunas (`codigo`, `nombre`) ordenadas por nombre | Pública |
| Categorías | `GET /api/v1/categorias`, `GET /api/v1/categorias/{codigo}` | 200 | Pública |
| | `POST /api/v1/categorias`, `PUT /api/v1/categorias/{codigo}` | 201 al crear, 200 al editar | Admin |
| | `DELETE /api/v1/categorias/{codigo}` | 204 (409 si tiene productos o es un paso del asistente) | Admin |
| Productos | `GET /api/v1/productos` (opcional `?categoria=cpu` o `?q=ryzen`), `GET /api/v1/productos/{sku}` | 200 | Pública |
| | `POST /api/v1/productos`, `PUT /api/v1/productos/{sku}` | 201 al crear, 200 al editar | Admin |
| | `DELETE /api/v1/productos/{sku}` | 204 (409 si figura en boletas) | Admin |
| Usuarios | `GET /api/v1/usuarios`, `GET /api/v1/usuarios/{run}` | 200 | Admin |
| | `POST /api/v1/usuarios`, `PUT /api/v1/usuarios/{run}` | 201 al crear, 200 al editar (404 si la comuna no existe, 409 si el correo es de otra cuenta o si se cambia el rol de la propia). La contraseña es obligatoria al crear; al editar, si no viene se conserva la actual | Admin |
| | `DELETE /api/v1/usuarios/{run}` | 204 (409 si tiene boletas o es la cuenta en sesión) | Admin |
| | `GET /api/v1/usuarios/me`, `PUT /api/v1/usuarios/me` | 200 con la cuenta del token; el `PUT` edita sus datos y, con `contrasenaActual` y `contrasenaNueva`, la contraseña (400 si la actual no coincide, 404 si la comuna no existe, 409 si el correo es de otra cuenta; nunca cambia el RUN ni el rol) | Cualquier rol con sesión |
| Boletas | `GET /api/v1/boletas` (opcional `?usuario=123456785`) | 200 | Admin y Logística (todas); Cliente (solo las suyas, ignora `?usuario=`) |
| | `GET /api/v1/boletas/{numero}` | 200 (404 si no existe o no es del cliente) | Admin y Logística; Cliente solo la suya |
| | `POST /api/v1/boletas` | 201 (404 si falta un producto o la comuna, 409 sin stock o si un choque con otra compra simultánea persiste) | Pública; con token, a nombre de la cuenta |

**Swagger.** La documentación interactiva está en http://localhost:8080/swagger-ui.html y la especificación
OpenAPI en `/v3/api-docs`; ambas son públicas y se apagan con `SWAGGER_ENABLED=false`. Para probar una ruta
privada: (1) `POST /api/v1/auth/login` con una cuenta de ejemplo (el cuerpo ya viene relleno con
`camila@gmail.com`); (2) copiar el `accessToken` de la respuesta; (3) pulsar **Authorize** y pegarlo. Dura 15
minutos. Cada operación indica el rol necesario y sus respuestas (400, 401, 403 solo donde algún rol queda fuera, 404, 409); el candado marca
las privadas y `POST /boletas` acepta el token pero no lo exige. Los errores comparten el esquema `ErrorResponse`.

Todas las rutas cuelgan de `/api/v1/`; las rutas sin versión (`/api/productos`) ya no existen: sin token
responden 401, porque la seguridad exige sesión en toda ruta no declarada antes de llegar al 404, y con
token responden 404. El identificador (código, SKU o RUN) no cambia al editar: en `PUT` manda el de la ruta.
Las boletas solo se registran y se consultan: no hay `PUT` ni `DELETE`.

`POST /api/v1/boletas` recibe el comprador (`nombre`, `correo`, `direccion`, `comuna` con uno de los códigos de `GET /comunas`), `entrega`
(`DOMICILIO` o `RETIRO`), `medioPago` y `lineas` (`sku` y `cantidad`). La cuenta compradora sale del
token; sin token la compra es de invitado. Los precios y el envío nunca vienen del cliente. En una sola
transacción el servidor valida el stock de todas las líneas, congela el precio vigente (con el
descuento), calcula el envío (domicilio $4.990, gratis desde $200.000; retiro gratis), descuenta el
stock y numera la boleta `ORD-AAAA-NNNN`. La respuesta trae el detalle, el subtotal, el envío, el
total y el desglose de IVA (neto + IVA = total). Las líneas con el mismo SKU se suman; si la suma supera
2147483647 unidades (el máximo de un `int`), responde 400 en vez de desbordar.

#### Autenticación

`POST /api/v1/auth/login` con `{"correo": "...", "contrasena": "..."}` responde:

```json
{ "accessToken": "eyJ...", "refreshToken": "eyJ...", "tipo": "Bearer", "expiraEn": 900,
  "run": "123456785", "nombre": "Camila", "rol": "CLIENTE" }
```

Las rutas privadas piden `Authorization: Bearer <accessToken>`. El token de acceso dura 15 minutos y
el de renovación 7 días; con `POST /api/v1/auth/refresh` y `{"refreshToken": "..."}` se obtienen
tokens nuevos (el rol se lee de nuevo de la base). Son JWT firmados con HS256 que llevan el correo
(`sub`), el RUN, el rol, el tipo (`acceso` o `renovacion`, para que uno no sirva como el otro) y la
expiración; el de renovación lleva además la sesión (`sid`) y su propio identificador (`jti`). Un token alterado, vencido o del tipo equivocado responde 401, también en las rutas
públicas. Para mostrarlo en una demo hay que cambiar un carácter del medio: si se agrega uno al final,
jjwt descarta los bits sobrantes del base64 de la firma, que sigue siendo la misma, y el token se acepta
(no permite falsificar nada). Con un rol sin permiso responde 403. Un error de login no distingue entre correo
inexistente y contraseña incorrecta.

**Sesiones.** Cada login abre una sesión y el token de renovación **sirve una sola vez**: `POST /auth/refresh`
entrega uno nuevo (misma sesión, otro `jti`) y el anterior deja de valer. Si alguien presenta un token que ya se
usó, la sesión entera se cierra y responde 401: quien tenga la copia robada y quien tenga la original quedan
fuera, y hay que iniciar sesión de nuevo. El cambio de `jti` es una sola sentencia `UPDATE ... WHERE jti_actual = ?`,
así que de varias renovaciones simultáneas con el mismo token solo una gana. `POST /auth/logout` con el token de
renovación borra la sesión (el botón «Cerrar sesión» lo llama, sin esperar la respuesta). El token de acceso en
curso sigue valiendo hasta que vence (15 minutos): se valida solo con la firma. Una tarea programada
(`LimpiezaDeSesiones`, cada hora) borra las sesiones vencidas; no se hace en el login porque dos logins
simultáneos borrarían las mismas filas y MariaDB hace fallar a uno.

Los errores tienen siempre el formato `ErrorResponse`, también los que genera Spring (405, 415, 406), que por
defecto responderían `application/problem+json` con el detalle en inglés:

```json
{ "estado": 400, "mensaje": "Hay campos invalidos.",
  "errores": { "precio": "El precio no puede ser negativo." },
  "fecha": "2026-10-28T20:15:00" }
```

| Código | Cuándo |
|---|---|
| 400 | Falla una validación, el JSON está mal formado o el DV del RUN no coincide |
| 401 | Falta la sesión, el token es inválido o está vencido, o las credenciales del login son incorrectas |
| 403 | La sesión es válida pero el rol no tiene permiso para esa ruta |
| 404 | El registro, la categoría de un producto o la ruta no existen |
| 405 | El método HTTP no está permitido en la ruta (la cabecera `Allow` lista los que sí) |
| 406 | El `Accept` pide un formato que la API no produce; el error se entrega igual como JSON |
| 409 | Código, SKU, RUN o correo repetido; categoría con productos o del asistente; producto o usuario con boletas; eliminar la propia cuenta o cambiarle el rol; sin stock; dos escrituras simultáneas que chocan en la base (la compra se repite sola hasta 5 veces antes de responderlo) |
| 415 | El `Content-Type` no es `application/json` (la cabecera `Accept` lista los admitidos) |
| 500 | Error inesperado (el detalle solo queda en el log) |

Una lectura pública no necesita token. Una escritura sí: primero se inicia sesión con una cuenta de
administrador y el `accessToken` va en `Authorization` (sin él, el `POST` responde 401):

```
curl "http://localhost:8080/api/v1/productos?categoria=cpu"

TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login -H "Content-Type: application/json" \
  -d '{"correo": "admin@duoc.cl", "contrasena": "admin1234"}' | sed -E 's/.*"accessToken":"([^"]+)".*/\1/')
curl -X POST http://localhost:8080/api/v1/productos -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{ "sku": "CPU-NUEVO-1", "nombre": "Procesador de prueba", "precio": 99990, "stock": 10, "categoria": "cpu" }'
```

### 11.5 Validación y simplificaciones

Las reglas son las del frontend (sección 5): categoría con código de 3–30 (minúsculas, números,
guiones); producto con SKU de 3–50 (letras, números, guiones y guiones bajos: va en la ruta `/productos/{sku}`), precio ≥ 0 de hasta 10 dígitos enteros y 2 decimales, descuento 0–90,
stock ≥ 0, e imagen y video de hasta 255 caracteres; usuario con RUN válido, correo de `duoc.cl`,
`profesor.duoc.cl` o `gmail.com` y contraseña de 4–10. Cada límite coincide con su columna, así un valor
demasiado largo o un precio que no cabe en `decimal(12,2)` responde 400 y no 409 ni 500.

- Un campo entero (descuento, stock, stock crítico, cantidad) con decimales, como `15.7`, responde 400 («El
  cuerpo de la solicitud no es valido.»): `spring.jackson.deserialization.accept-float-as-int: false` en
  `application.yml` evita que se trunque en silencio.
- En `PUT /usuarios/me`, la contraseña nueva debe ser distinta de la actual (400), igual que en la interfaz.
- Una categoría no recibe el paso del asistente (`orden`): la nueva no tiene y la editada conserva el suyo.
  Los pasos los fija `CargaInicial`, porque el recorrido depende de la tabla de compatibilidad.

- El correo se acepta con mayúsculas (`Camila@Gmail.com`), pero se guarda y se busca en minúsculas: es
  la misma cuenta al registrarse, al iniciar sesión y al comprobar si está repetido.
- La comuna del usuario y de la boleta es una clave foránea a `comunas`; un código inexistente da 404. No se guarda región (ver la sección 9). Un cuerpo que aún traiga `region` no falla: la API ignora el campo.
- La contraseña se guarda **cifrada con BCrypt** y nunca aparece en las respuestas.
- El token de acceso no se puede revocar: tras un logout, o tras cerrarse una sesión por un token de
  renovación reutilizado, sigue sirviendo hasta que vence (15 minutos). Cambiar la contraseña no cierra las demás
  sesiones. La rotación es estricta, sin margen de gracia: duplicar una pestaña copia la sesión, y la primera que
  renueve deja fuera a la otra; si una respuesta de renovación se pierde en la red, la siguiente renovación se toma
  por una reutilización y también hay que iniciar sesión de nuevo. Tampoco hay límite de intentos de login.
- El rol viaja en el token: si un administrador cambia el rol de alguien, el cambio rige al renovar
  el token de acceso (hasta 15 minutos). La interfaz lo refleja en cuanto se renueva, sin recargar: la
  cabecera y las rutas protegidas se actualizan (un administrador degradado ve «Acceso denegado» en el panel).
- `JWT_SECRET` tiene un valor de desarrollo; en producción debe ser otro, de al menos 32 caracteres.
- `ddl-auto: create-drop` recrea las tablas en cada arranque y las elimina al detener la API: solo sirve en un entorno de pruebas, y no hay migraciones.
- Faltan la compatibilidad de componentes y los blogs del modelo completo.
- Las 232 pruebas no usan MariaDB. La mayoría son unitarias (Mockito y MockMvc); las de
  `SeguridadWebTest` levantan el filtro de seguridad real con tokens reales para recorrer las reglas
  de acceso por rol, y `SwaggerTest` arranca la aplicación completa con H2 en memoria (solo en pruebas,
  no entra en la imagen) para revisar la especificación OpenAPI, recorrer login → token → consulta y comprobar el CORS
  por defecto; `SesionesTest`
  recorre por HTTP el ciclo de las sesiones (rotación, reutilización, logout, cascada al eliminar una cuenta y 8
  renovaciones simultáneas con el mismo token); `EsquemaTest`
  hace lo mismo para comprobar las restricciones y las claves foráneas del esquema que Hibernate crea.
  H2 no reproduce los choques entre transacciones de MariaDB 11.8, así que `BoletaReintentoTest` los
  simula con un espía y la corrección se comprobó además a mano contra MariaDB real (sección 12.3).

## 12. Evaluación 3: estado y entregables

Evaluación Parcial N° 3 (DSY1104, 40 % de la nota final): integrar un backend Spring Boot con la base
de datos, exponer una API REST documentada en Swagger, asegurarla con roles y JWT, y conectarla con el
frontend. Todo el código está hecho (tabla 12.2). Los documentos de la sección 12.1 se regeneraron el 29-11-2026 con la API
de hoy (25 endpoints y la tabla `sesiones`), con los pantallazos que se toman a mano ya incluidos (12.1).
Este apartado resume cómo se cumple cada indicador; la sección 11 describe la API en detalle.

### 12.1 Entregables y presentación

- Repositorio público de GitHub (el Anexo 1 pide uno de frontend y otro de backend; el docente permite un único repositorio, sección 9) y ambos proyectos comprimidos (`.zip`).
- Documento ERS, manual de usuario (con pantallazos), documentación de APIs y documento «APIs e
  Integración» (modelo de la base, endpoints, pruebas y resultados de la comunicación).
- Presentación de 15 min por equipo con demostración integrada, más 5 min de preguntas. La defensa es
  individual: cada integrante responde sobre el código y sus cambios en GitHub.

Los documentos generados se rehacen con el script de su carpeta, que deja el resultado en `salida/` (no se
versiona). Requieren LibreOffice con su módulo `uno` de Python y, los `.docx`, pandoc 3 y `lxml`. Los dos
`.docx` comparten `entregables/comun/docx.sh`: toma la página de la plantilla del curso, pone un borde de
1 px a cada imagen y no separa el rótulo de una figura de su imagen. Las capturas del manual las toma
`entregables/manual/capturar.py` con Playwright, recorriendo la tienda en marcha (`PANTALLAZOS.md` explica
cómo).

| Documento | Carpeta y comando | Estado |
|---|---|---|
| ERS (IEEE 830) | `ERS - Ensambla.me.docx`, en la raíz | Rev. 4.2 (02-12-2026): RF-28 (API REST), sesión que se mantiene al recargar, visión general y correcciones. Desde la 4.1: comuna como tabla y sin regiones, sesión revocable, cifras de pruebas, y modelos lógico y físico nuevos (`entregables/ers/modelo-logico.svg`). Se edita a mano: no tiene generador |
| APIs e Integración (Anexo 2) | `entregables/integracion/`, `./generar.sh` | Versión 1.1 (29-11-2026), con los 25 endpoints, la tabla `sesiones`, la rotación del token y las pruebas ejecutadas contra MariaDB. Incluye los 11 pantallazos tomados a mano el 29-11-2026 (la interfaz junto al panel «Red» y la consulta a MariaDB, `PANTALLAZOS.md`) |
| Documentación de APIs (Anexo 3) | `entregables/apis/`, `./generar.py` | Versión 1.1 (29-11-2026), sobre la plantilla del curso, con los 25 endpoints (incluye `POST /auth/logout`) |
| Manual de usuario (Anexo 4) | `entregables/manual/`, `./generar.sh` | Versión 1.1 (29-11-2026), con las 42 capturas automáticas tomadas de nuevo (sin regiones) y 25 endpoints, y el pantallazo de la terminal de Docker (`img/01-docker.png`), tomado a mano |
| Proyectos comprimidos | `entregables/comprimir.sh`, deja los `.zip` en `entregables/comprimidos/` | Se arman desde el último commit, así que se vuelven a armar al final: `ensamblame-frontend.zip` y `ensamblame-backend.zip` (con `database/`) |

**Antes de entregar:** no queda nada pendiente (el docente ya permite MariaDB y un único repositorio). Si el código o un documento cambia después,
se regenera con el script de su carpeta y se vuelven a armar los `.zip` con `entregables/comprimir.sh` tras el último commit (los `.zip` y la carpeta
`salida/` de cada documento no se versionan). Si cambia lo que muestra un pantallazo, se vuelve a tomar y se ajusta su rótulo en el documento.

### 12.2 Estado frente a la rúbrica

| Indicador | Peso | Hoy | Falta |
|---|---:|---|---|
| IE3.1.1 Backend y base de datos | 8 % | CRUD de categorías, productos y usuarios, y boletas con detalle y compra transaccional (sección 12.3), sobre MariaDB 11.8 (justificada en la sección 9) con restricciones `CHECK` y claves foráneas de la medida de su padre | Nada pendiente (el docente permite MariaDB) |
| IE3.2.1 API REST y Swagger | 8 % | 25 operaciones CRUD, de boletas y de auth, versionadas en `/api/v1/...` y documentadas en Swagger UI (12.6); todo error responde con `ErrorResponse` | Nada pendiente: el Documento de APIs (12.1) ya trae las 25 |
| IE3.3.1 Autenticación JWT y roles | 6 % | Login, registro y logout, JWT de acceso (15 min) y de renovación (7 días, de un solo uso: reutilizarlo cierra la sesión), filtro de seguridad y permisos por rol (12.5) | Nada pendiente en el backend |
| IE3.2.2 Integración backend-frontend | 6 % | `fetch` desde React con `src/services/` para catálogo, usuarios, boletas, registro, login y compra (12.8) | El código está completo. El indicador evalúa la justificación de la integración, que se entrega en el Documento APIs e Integración (12.1): ya está regenerado (25 endpoints) y con sus 11 pantallazos |
| IE3.3.2 Sesión en el frontend | 6 % | Tokens JWT en `sessionStorage`; recargar mantiene la sesión, el token se renueva solo, el rol nuevo se refleja sin recargar y «Cerrar sesión» la revoca en la API (12.8) | Nada pendiente (el razonamiento de seguridad está en 12.8) |
| IE3.3.3 Restricciones en el frontend | 6 % | `RutaProtegida` según el rol de la sesión (el del token) y la API vuelve a comprobarlo (12.8) | Nada pendiente |

Los indicadores de la presentación (IE3.1.2, 3.2.3, 3.2.4, 3.3.4, 3.3.5 y 3.3.6, 60 % en total)
piden explicar lo mismo de forma individual.

### 12.3 Base de datos

Modelo propuesto por el curso: `USUARIO → BOLETA → DETALLE_BOLETA ← PRODUCTO ← CATEGORIA`. `BOLETA` y
`DETALLE_BOLETA` son la `ORDEN` y el `ITEM_ORDEN` del frontend (sección 4), con los mismos campos. Se suma
`COMUNA`, a la que apuntan `USUARIO` y `BOLETA`, y `SESION`, que apunta a `USUARIO` (sección 9). Se mantiene MariaDB (compatible con MySQL) en
`database/`.

```mermaid
erDiagram
  CATEGORIA ||--o{ PRODUCTO : clasifica
  USUARIO |o--o{ BOLETA : realiza
  BOLETA ||--|{ DETALLE_BOLETA : detalla
  PRODUCTO ||--o{ DETALLE_BOLETA : figura
  COMUNA ||--o{ USUARIO : reside
  COMUNA ||--o{ BOLETA : despacho
  USUARIO ||--o{ SESION : abre

  SESION {
    string id PK "uuid, claim sid del token"
    string usuario FK "RUN, borrado en cascada"
    string jtiActual "token de renovacion vigente"
    datetime expiraEn "req, con indice"
  }
  COMUNA {
    string codigo PK "nombre en minusculas y con guiones"
    string nombre "req"
  }
  BOLETA {
    string numero PK "ORD-AAAA-NNNN"
    string usuario FK "RUN, nulo = invitado"
    date fecha "req"
    string nombre "req, comprador"
    string correo "req"
    string direccion "req"
    string comuna FK "req"
    string entrega "DOMICILIO o RETIRO"
    number costoEnvio "req, >= 0"
    string medioPago "Tarjeta terminada en NNNN"
  }
  DETALLE_BOLETA {
    string boleta PK, FK
    string producto PK, FK
    int cantidad "req, >= 1"
    number precioUnitario "req, precio vigente al comprar"
  }
```

`CATEGORIA`, `PRODUCTO` y `USUARIO` ya existían; `BOLETA`, `DETALLE_BOLETA` y `COMUNA` están implementadas (sección 11.4). Reglas aplicadas:

- La compra (`POST` de la boleta) es una sola transacción: valida el stock de cada línea, guarda el
  precio vigente (con el descuento aplicado), descuenta el stock y calcula el envío (domicilio $4.990,
  gratis desde $200.000; retiro gratis). Si algo falla no cambia nada. Neto, IVA (19 %) y total no se
  guardan: se calculan al responder.
- El número sigue el formato `ORD-AAAA-NNNN`, correlativo dentro del año.
- Integridad: no se elimina un producto con boletas ni un usuario con boletas (409, como la categoría
  con productos). Así una boleta nunca pierde su detalle (RF-22).
- La fecha de la boleta es la del reloj de la API en `America/Santiago` (`API_TZ`, sección 11.2).
- Las tablas las crea JPA en cada arranque (`ddl-auto: create-drop`, sección 9) y `CargaInicial` carga las comunas, el catálogo, 3 usuarios y 3 boletas de ejemplo.
- El correlativo se calcula leyendo la última boleta del año: dos compras simultáneas de productos
  distintos pueden pedir el mismo número, y dos del mismo producto se pisan al descontar el stock.
  MariaDB 11.8 aísla por instantánea (`innodb_snapshot_isolation`): la transacción que llega segunda falla con
  «Record has changed since last read» en vez de esperar. La API deshace esa compra y la repite entera, en una
  transacción nueva (`@Retryable` en `BoletaService.crear`: hasta 5 reintentos con una espera de 20 ms más un
  margen al azar de hasta 40 ms), de modo que el cliente no lo nota. Solo si el choque sigue tras los reintentos
  responde 409 («intenta de nuevo») sin cambiar nada; un «sin stock» no se reintenta. Con MariaDB 11.8 real, 9, 20
  y 40 compras simultáneas terminaron todas en 201 con números de boleta únicos y el stock descontado una vez por
  unidad; antes de esto, 8 de 9 respondían 500. El manejador de errores responde 409, y no 500, a cualquier
  choque de este tipo, no solo en las compras.

**Restricciones en la base.** El esquema sale de las entidades (`ddl-auto: create-drop`), por eso `database/init/`
está vacío a propósito: un script puesto ahí lo descartaría Hibernate al arrancar. Las restricciones van en las
anotaciones (`@Column(check = ...)`) y así la base rechaza un valor absurdo aunque una escritura se salte la
validación de la API (el desbordamiento de las líneas repetidas llegó a guardar `cantidad = -2`):

| Tabla | Columna | Restricción |
|---|---|---|
| `productos` | `stock` | `>= 0` (`ck_productos_stock`) |
| | `stock_critico` | `>= 0`, admite nulo (`ck_productos_stock_critico`) |
| | `precio` | `>= 0` (`ck_productos_precio`) |
| | `descuento` | de 0 a 90, admite nulo (`ck_productos_descuento`) |
| `detalles_boleta` | `cantidad` | `> 0` (`ck_detalles_boleta_cantidad`) |
| | `precio_unitario` | `>= 0` (`ck_detalles_boleta_precio_unitario`) |
| `boletas` | `costo_envio` | `>= 0` (`ck_boletas_costo_envio`) |

La API valida primero y responde 400 con el mensaje de cada campo; la base es la segunda línea. Si una restricción
llegara a fallar, el cliente recibe el 409 genérico de «choque» (después de los reintentos de la compra) y no un
500. Las claves foráneas de `detalles_boleta` miden lo mismo que las claves que referencian (`varchar(14)` y
`varchar(50)`; `@MapsId` las dejaba en `varchar(255)`). Se comprobó en MariaDB 11.8 real: el esquema trae las siete
restricciones y cada valor fuera de rango falla con el error 4025 «CONSTRAINT … failed», mientras que los de
borde (`stock = 0`, `descuento = 90`, los opcionales en nulo) se aceptan; `EsquemaTest` lo repite sobre H2.

**Sesiones.** La tabla `sesiones` (`usuario_run varchar(9)`, `ON DELETE CASCADE`, índice por `expira_en`) se comprobó
en MariaDB 11.8 real: 30 rondas de 10 renovaciones simultáneas con el mismo token dieron exactamente una 200 por
ronda (el resto, 401) y ningún 5xx; 60 sesiones completas (login, 5 renovaciones en cadena y logout), 12 a la vez,
terminaron sin fallos, y eliminar una cuenta con una sesión abierta (204) dejó 0 filas y su token en 401. Una primera
versión borraba las sesiones vencidas en cada login, y ahí 47 de 60 logins simultáneos respondieron 409 (error 1020
«Record has changed since last read»); por eso la limpieza es una tarea aparte. H2 no reproduce ese choque.

### 12.4 Endpoints

Todas las rutas cuelgan de `/api/v1/` y ya están implementadas y documentadas en Swagger (sección 11.4).
Formato del Anexo 3.
Roles: Admin (`ADMIN`), Logística (`LOGISTICA`, el «Vendedor» del enunciado) y Cliente (`CLIENTE`).

| Método y ruta | Descripción | Entrada | Respuestas | Tipo | Roles |
|---|---|---|---|---|---|
| `POST /auth/login` | Inicia sesión y entrega los tokens | `{correo, contrasena}` | 200 `{accessToken, refreshToken, tipo, expiraEn, run, nombre, rol}`, 400, 401 | Pública | — |
| `POST /auth/registro` | Registra un Cliente | Datos de RF-01 | 201, 400, 409 | Pública | — |
| `POST /auth/refresh` | Renueva los tokens; el de renovación sirve una sola vez | `{refreshToken}` | 200, 400, 401 | Pública | — |
| `POST /auth/logout` | Cierra la sesión (revoca el token de renovación) | `{refreshToken}` | 204, 400 | Pública | — |
| `GET /categorias`, `/categorias/{codigo}` | Lista o detalla categorías | — | 200, 404 | Pública | — |
| `POST`, `PUT`, `DELETE /categorias…` | Mantenedor de categorías | `CategoriaRequest` | 201/200/204, 400, 404, 409 | Privada | Admin |
| `GET /productos` (`?categoria=`, `?q=`), `/productos/{sku}` | Lista o detalla productos | — | 200, 404 | Pública | — |
| `POST`, `PUT`, `DELETE /productos…` | Mantenedor de productos | `ProductoRequest` | 201/200/204, 400, 404, 409 | Privada | Admin |
| `GET /usuarios`, `/usuarios/{run}` | Lista o detalla usuarios | — | 200, 404 | Privada | Admin |
| `POST`, `PUT`, `DELETE /usuarios…` | Mantenedor de usuarios | `UsuarioRequest` | 201/200/204, 400, 404, 409 | Privada | Admin |
| `GET /usuarios/me` | Perfil de la cuenta en sesión | — | 200, 401 | Privada | Todos |
| `PUT /usuarios/me` | Edita la cuenta en sesión (y su contraseña) | `PerfilRequest` | 200, 400, 401, 409 | Privada | Todos |
| `GET /boletas` | Lista las boletas | — | 200, 401 | Privada | Admin y Logística (todas), Cliente (las suyas) |
| `GET /boletas/{numero}` | Detalle con neto, IVA y total | — | 200, 401, 404 | Privada | Admin y Logística; Cliente solo la suya |
| `POST /boletas` | Registra la compra (12.3) | Comprador, entrega, medio de pago y líneas `{sku, cantidad}` (sin RUN: sale del token) | 201, 400, 409 (sin stock o choque simultáneo) | Pública, con token opcional (con él, queda a nombre de la cuenta) | — |

### 12.5 Seguridad (JWT y roles)

Implementada con `spring-boot-starter-security` y `jjwt` 0.12.6:

- Sesión sin estado (`STATELESS`, sin CSRF porque el token va en la cabecera). `JwtAuthFilter` lee
  `Authorization: Bearer <token>`, verifica firma y vigencia, y deja al usuario autenticado con su rol
  (`ROLE_ADMIN`, `ROLE_LOGISTICA` o `ROLE_CLIENTE`). Se conserva el cifrador BCrypt.
- Las reglas de acceso están todas en `SeguridadConfig` (una sola lista de rutas y roles, la tabla 12.4).
- Token de acceso de 15 min y de renovación de 7 días (`jwt.acceso-minutos` y `jwt.renovacion-dias` en
  `application.yml`), firmados con HS256. El claim `tipo` impide usar uno por el otro.
- El token de renovación se rota en cada uso y se puede revocar (tabla `sesiones`, sección 11.4): el reuso de
  uno ya canjeado cierra la sesión entera, y `POST /auth/logout` la cierra a pedido. El de acceso sigue siendo
  sin estado.
- La clave viene de `JWT_SECRET` (mínimo 32 caracteres; si es más corta la app no arranca). En desarrollo
  tiene un valor por defecto, como las credenciales de la base. **No sirve para producción.** Con Docker
  se cambia en `backend/.env`.
- Sin token o con token inválido o vencido: 401. Con un rol sin permiso: 403. Ambos con el formato
  `ErrorResponse` de la sección 11.4.
- La identidad de una compra o de una consulta de boletas sale siempre del token, nunca del cuerpo ni
  de la URL, así que un cliente no puede hacerse pasar por otro.
- Un administrador no puede eliminar su propia cuenta ni cambiarle el rol (409): la cuenta del token se
  compara con la de la ruta. Así nadie deja el sistema sin administrador por error.
- CORS permite por defecto los orígenes del frontend (`http://localhost:5173` y `http://localhost:8081`, también
  sin Docker) y la cabecera `Authorization`.

### 12.6 Swagger

Implementado con `springdoc-openapi-starter-webmvc-ui` 3.2.0: interfaz en `/swagger-ui.html` y
especificación OpenAPI 3.1 en `/v3/api-docs`, ambas públicas (`SWAGGER_ENABLED=false` las apaga).

- `OpenApiConfig` define el título, la versión `v1`, cómo autenticarse y el esquema Bearer para «Authorize».
  Un personalizador agrega 401 a toda operación privada, 403 solo a las que exigen el rol ADMIN (las que sirven a
  cualquier rol con sesión se marcan con la extensión `x-cualquier-rol`, que no sale en la especificación) y fija
  `ErrorResponse` como cuerpo de cualquier error, así no se repite en cada método.
- Cada controlador lleva `@Tag`; cada método, `@Operation` (resumen y rol requerido) y `@ApiResponse` con
  los códigos de la tabla 12.4. Los DTO traen `@Schema` con descripción y ejemplo, de modo que «Try it out»
  ya viene con cuerpos válidos.
- Solo se documenta `/api/v1/**`.

### 12.7 Pruebas y orden de trabajo

Mismo estilo de la sección 11 (JUnit 5, Mockito y MockMvc). Hay pruebas de la compra (stock
insuficiente, precio congelado, descuento de stock, envío), del servicio de tokens (generación,
vencimiento, firma alterada, renovación), del login y del registro (también con el correo en mayúsculas),
de las reglas de cada mantenedor (`ProductoServiceTest`, `CategoriaServiceTest`, `UsuarioServiceTest`, con
la propia cuenta y el paso del asistente), de cada error (`ResponseEntityHandlerTest`), del reintento de las compras simultáneas
(`ConflictoDeConcurrenciaTest`, `BoletaReintentoTest`), del esquema (`EsquemaTest`) y de acceso por rol: `SeguridadWebTest`
recorre las rutas con el filtro de seguridad real y comprueba 200, 401 y 403 según el rol; `SwaggerTest`
arranca la aplicación con H2 y comprueba que toda ruta esté documentada, con resumen, seguridad y errores, que el
403 documentado coincida con lo que reciben un Logística y un Cliente reales, y que la configuración real de Jackson
rechace un entero con decimales.

1. ~~Entidades y repositorios de `Boleta` y `DetalleBoleta`.~~ Hecho.
2. ~~Servicio de compra y endpoints de boletas.~~ Hecho, con sus pruebas.
3. ~~Versionado `/api/v1/`.~~ Hecho.
4. ~~Spring Security, JWT y permisos por rol.~~ Hecho.
5. ~~Swagger.~~ Hecho.
6. ~~Pruebas.~~ Hechas.
7. ~~Integración del frontend con la API.~~ Hecha (12.8), con `PUT /usuarios/me` para el perfil.
8. ~~Auditoría del código y del README.~~ Hecha (12.9), y una segunda contra el enunciado y la rúbrica (12.10).
9. ~~Documentos de la sección 12.1.~~ Generados el 29-11-2026, con sus pantallazos.

### 12.8 Integración del frontend con la API

- **Cliente HTTP** (`src/services/api.js`): `fetch` con la URL base `VITE_API_URL` (por defecto
  `http://localhost:8080/api/v1`; en Docker es un `ARG` del `Dockerfile`, así que cambiarla exige reconstruir la
  imagen). Agrega `Authorization: Bearer` (menos a `/auth`, cuyas credenciales van en el cuerpo: la API rechaza con 401
  un token vencido hasta en las rutas públicas, y con una sesión vencida abierta no se podría iniciar otra),
  convierte los errores a `{ ok: false, estado, mensaje }` (un 400 junta el mensaje de cada campo) y nunca lanza.
- **Sesión**: `POST /auth/login` y luego `GET /usuarios/me` (el login no trae apellidos ni correo). Los tokens
  quedan en `sessionStorage["sesion"]`: recargar mantiene la sesión y cerrar la pestaña la termina. Ante un 401 el
  cliente renueva el token **una vez** (`POST /auth/refresh`, compartido si varias llamadas fallan a la vez) y repite
  la llamada; si no se puede, borra la sesión y la interfaz vuelve al inicio de sesión. Un 403 no cierra la sesión.
  Al renovar, el cliente emite un evento (`EVENTO_SESION_RENOVADA`) y `SesionProvider` vuelve a leer la sesión, pero solo
  la reemplaza si el rol cambió: así un ascenso o una degradación se ven sin recargar, y una renovación normal no
  vuelve a disparar efectos que dependen del objeto de sesión (el checkout pide de nuevo la cuenta). Si el usuario
  cerró sesión mientras se renovaba, la renovación no la recrea.
- **Roles**: `RutaProtegida` y los menús usan `sesion.rol` (el de `TokenResponse`), pero quien manda es la API: un
  administrador ve todo; Logística solo lee productos y boletas (no pide `GET /usuarios`; el nombre del cliente sale
  de la boleta); un Cliente ve solo sus boletas.
- **Datos**: `data/datos.js` guarda en memoria lo que entrega la API, con la forma que ya usaba la interfaz
  (`adaptadores.js` traduce `usuario`→`cliente`, `detalles`→`itemsOrden`, `""`↔`null`). Carga el catálogo y las
  comunas (`GET /comunas`) al abrir la app y las boletas (y, para un administrador, los usuarios) al iniciar sesión.
  Si la API no responde, la app muestra un aviso con «Reintentar».
- **Compra**: `POST /boletas` con `{nombre, correo, direccion, comuna, entrega, medioPago, lineas}`; el servidor
  calcula precios, envío y total, descuenta el stock y toma la cuenta del token. La pasarela de pago sigue simulada
  en el cliente. Un invitado no puede consultar su boleta después (`GET /boletas` exige sesión), así que se muestra
  la que devolvió la compra y se guarda en `sessionStorage["ultimaBoleta"]`.
- **Perfil**: `GET` y `PUT /usuarios/me` (datos propios y cambio de contraseña con la actual; nunca RUN ni rol).
  Al editar un usuario como administrador, la contraseña es opcional: si el campo queda vacío viaja como `null` y
  la API conserva la actual, que nunca entrega.
- **Datos distintos**: la tienda ya no usa el catálogo de `semillas.js` sino el que carga `CargaInicial` del backend
  (9 productos y 9 categorías).
- **Seguridad de la sesión**: los tokens están en `sessionStorage` y no en `localStorage` ni en una cookie. `sessionStorage` termina con
  la pestaña y no se comparte entre pestañas (duplicar una copia la sesión), así que no queda una sesión abierta en el navegador tras
  cerrarlo; y como el token solo viaja si el cliente lo pone en la cabecera `Authorization`, el navegador no lo manda solo a la API y no
  hace falta protección CSRF. El riesgo que se acepta es el de cualquier token que JavaScript pueda leer: un XSS lo expondría. Lo reduce
  que React escapa lo que pinta y que el frontend no usa `dangerouslySetInnerHTML` ni `innerHTML` (se comprobó con `grep` en `src/`), y lo
  limitan el acceso de 15 minutos y la renovación de un solo uso, con detección de reuso y revocación por logout (sección 11.4). Una
  cookie `httpOnly` evitaría la lectura, pero exigiría proteger la API contra CSRF y configurar CORS con credenciales, y se descartó por ese costo.
- **Comunicación eficiente**: el catálogo y las comunas se piden una vez al abrir la app y quedan en memoria (`data/datos.js`), así que
  cambiar de vista no hace peticiones. Lo privado (las boletas y, para un administrador, los usuarios) se pide al iniciar sesión o cuando
  cambia el rol, y tras una escritura se relee lo que cambió: el catálogo tras tocar productos o categorías o tras una compra (cambia el
  stock), y lo privado tras tocar usuarios. Las llamadas que fallan juntas por un token vencido comparten una sola renovación y se repiten
  una vez. La compra es una sola llamada (`POST /boletas`): el servidor calcula precios, envío y total y descuenta el stock.

### 12.9 Auditoría (07-11-2026)

Revisión del backend, del frontend, de los archivos de Docker y de este README después de la integración.
Se corrigieron estos hallazgos, cada uno con sus pruebas:

| Hallazgo | Prioridad | Corrección |
|---|---|---|
| En Docker la API corría en UTC: una compra hecha después de las 21:00 (hora de Chile) quedaba con la fecha del día siguiente, y el 31-12 recibía el correlativo del año siguiente | Media | `TZ` de la JVM en `backend/docker-compose.yml` (`API_TZ`, por defecto `America/Santiago`) |
| «No eliminar la propia cuenta» y «no eliminar un paso del asistente» solo los aplicaba la interfaz; por la API (Swagger) se podía. Nadie impedía que un administrador se quitara el rol | Media | 409 en `UsuarioService` y `CategoriaService`; select de tipo deshabilitado en la propia cuenta (`FormularioUsuario.jsx`) |
| La interfaz validaba el correo en minúsculas pero lo enviaba como se escribió: `Camila@GMAIL.com` pasaba el formulario y la API lo rechazaba | Media | `adaptadores.js` envía el correo en minúsculas; la API acepta mayúsculas en el dominio y guarda y busca en minúsculas |
| `region`, `comuna`, `imagen` y `video` no tenían largo máximo: un valor largo daba 500 en vez de 400 | Baja | `@Size` en `RegistroRequest`, `UsuarioRequest` y `ProductoRequest` |
| Un choque de integridad en la base (correlativo o correo repetidos por dos peticiones simultáneas) respondía 500 | Baja | `ResponseEntityHandler` responde 409 (en MariaDB 11.8 hizo falta además el reintento de la compra, sección 12.3) |
| Una sesión cuyo token ya no se podía renovar (por ejemplo, de un usuario eliminado) dejaba la tienda en «No pudimos cargar la tienda» | Baja | `services/api.js` cierra la sesión y repite la lectura (solo un `GET`) sin token |
| `CategoriaService` no tenía pruebas | Baja | `CategoriaServiceTest` (9 pruebas) |
| Código y comentarios de la tienda simulada: `ordenesDe` solo se usaba en pruebas y `context/datos.js` hablaba de datos simulados | Baja | `ordenesDe` eliminado; comentarios al día |

Siguen como limitaciones conocidas (sección 11.5 y 12.3): token de acceso no revocable (el de renovación sí, sección 12.5), sin límite de intentos de
login, cambio de rol efectivo al renovar el token, `ddl-auto: update` sin migraciones y el correlativo
calculado al leer la última boleta (sus choques se reintentan, sección 12.3).

### 12.10 Auditoría (19-11-2026)

Revisión del proyecto contra este README y el enunciado de la Evaluación 3 (instrucciones, rúbrica y
plantillas de los anexos). Se volvieron a correr las pruebas, el lint y el build, y se probó la API con H2 y
`curl` (roles, tokens, CORS, compra y validaciones). Se corrigieron estos hallazgos, cada uno con sus pruebas
y en su propio commit:

| Hallazgo | Prioridad | Corrección |
|---|---|---|
| `/login?destino=/%5Cotro.com` (o con un tabulador, `/%09/otro.com`) pasaba el filtro de `destinoSeguro`, y después del login el navegador terminaba en otro sitio: una redirección abierta que contradecía RNF-02.3 | Alta | `destinoSeguro` resuelve el destino con `new URL` contra el origen del sitio y solo lo acepta si coincide (`context/sesion.js`) |
| Logística veía «Mis compras» en el encabezado y podía abrir `/mis-compras`, aunque el enunciado pide que el Vendedor no vea otros accesos | Media | `ROLES_CON_COMPRAS` (Cliente y Administrador) en las rutas, el encabezado y la confirmación de pago (`context/sesion.js`, `App.jsx`) |
| Editar un usuario desde el panel obligaba a escribirle una contraseña nueva: cambiarle la dirección le reemplazaba la clave | Media | La contraseña es obligatoria solo al crear; al editar, sin ella se conserva (`UsuarioRequest`, `UsuarioService`, `FormularioUsuario.jsx`) |
| Una prueba de `DatosProvider` fallaba a veces con carga: leía los datos antes de que corriera su `useEffect` | Media | El lector de la prueba usa `useLayoutEffect`. Forzando el peor orden de temporizadores, antes fallaban 6 de las 14 pruebas del archivo; ahora ninguna |
| La API truncaba los enteros con decimales (descuento 15.7 → 15), respondía 409 a un precio que no cabía en la columna, aceptaba una contraseña nueva igual a la actual y dejaba dar o quitar el paso del asistente a una categoría | Baja | `accept-float-as-int: false` en `application.yml`; `@Digits(10, 2)` en el precio, también validado en `FormularioProducto.jsx`; 400 en `UsuarioService.actualizarPerfil`; `CategoriaRequest` sin `orden` (sección 11.5) |
| Las pruebas de `FormularioProducto` revisaban la URL y el producto guardado sin esperar la navegación (1 fallo en 16 corridas con carga) | Baja | Esperan con `waitFor` y `findByRole`, como las de usuarios y categorías |
| El aviso al eliminar un producto decía que las órdenes conservan su detalle, pero un producto con órdenes ya no se puede eliminar | Baja | Texto corregido en `pages/admin/Productos.jsx` |

También se corrigió el README:
- La ruta sin versión responde 401 sin token y 404 con token (11.4).
- Agregar un carácter al final del JWT no lo invalida; para la demo se altera uno del medio (11.4).
- IE3.2.2 depende del Documento APIs e Integración (12.2).
- Al «punto a mejorar» de 3.5 le faltaban tres componentes.
- La sección 9 justifica los accesos de Logística y explica que un producto creado desde el panel no tiene
  compatibilidad en el asistente.
- Se actualizaron las cifras de pruebas (853 del frontend y 143 del backend) y de cobertura.

Fuera del código siguen pendientes los documentos de la sección 12.1, y falta confirmar con el docente si
sirven los enlaces a las carpetas `frontend/` y `backend/` de este único repositorio, ya que el enunciado pide
uno para cada proyecto. (Resuelto después: el docente permite un único repositorio, sección 9.)

### 12.11 Auditoría (29-11-2026)

Revisión del backend, del frontend y de la base contra el Anexo 1 y la rúbrica. Se probó la API en vivo con H2 y con MariaDB 11.8 real
(contenedor desechable) y el frontend en el navegador. Se corrigieron estos hallazgos, cada uno con sus pruebas y en su propio commit:

| # | Hallazgo | Prioridad | Corrección | Commit |
|---|---|---|---|---|
| 1 | Dos líneas del mismo SKU con `2147483647` desbordaban la suma de `consolidar()` y daban cantidad −2: pasaban la validación de stock y una compra sin sesión terminó con total negativo y el stock subió | Alta | `Math.addExact`: responde 400 si desborda | `9e8e24f` |
| 2 | Dos compras simultáneas respondían 500 en MariaDB 11.8 (`SnapshotIsolationException`), no 409 | Alta | `@Retryable` en `BoletaService.crear` y 409 si el choque persiste (12.3) | `30dc1ca` |
| 3 | Login atascado con un token de acceso vencido: el cliente mandaba el Bearer a `/auth` y la API lo rechaza con 401 hasta en rutas públicas | Media | `api.js` no envía el token a `/auth` | `9208fd3` |
| 4 | El token de renovación no se rotaba ni se podía revocar: el viejo seguía valiendo 7 días y no había logout en el servidor | Media | Tabla `sesiones`, renovación de un solo uso con detección de reuso y `POST /auth/logout` (11.4); en MariaDB, 30 rondas de 10 renovaciones simultáneas dieron una sola 200 por ronda | `dd2f331` |
| 5 | La base no tenía restricciones (el #1 llegó a guardar −2) y las FK de `detalles_boleta` eran `varchar(255)` | Media | `CHECK` en las entidades y FK de la medida de su padre (12.3) | `180c950` |
| 6 | SKU sin validar caracteres: `A/B C?x` creaba un producto que no se podía leer, editar ni borrar | Baja | `@Pattern` en `ProductoRequest` | `36dbb98` |
| 6b | La pantalla de login decía que los datos se simulan en arreglos JavaScript | Baja | Texto corregido en `Login.jsx` | `8981441` |
| 6c | 405, 415 y 406 salían como `application/problem+json` en inglés, y los 500 de Spring copiaban el mensaje de la excepción | Baja | `ResponseEntityHandler` los convierte a `ErrorResponse` (11.4) | `eeeda22` |
| 6d | CORS por defecto: solo 5173, así que la tienda en Docker (8081) recibía 403 con la API levantada con `mvn spring-boot:run` | Baja | Origen 8081 en el valor por defecto | `53ac587` |
| 6e | El rol de la interfaz no se actualizaba al renovar el token | Baja | `EVENTO_SESION_RENOVADA` (12.8) | `a3a02c5` |

Hoy hay 232 pruebas del backend y 885 del frontend. Después de la tabla se corrigió que Swagger declarara un 403 en
`GET` y `PUT /usuarios/me` y en la lectura de boletas, que cualquier rol con sesión usa y que por eso nunca lo recibe: ahora
el 403 solo figura donde un rol queda fuera (ADMIN) y `SwaggerTest` lo contrasta con las respuestas reales. Los cuatro documentos de la sección 12.1 se regeneraron con estas correcciones; al hacerlo también
se enmendó que el ERS y el manual dijeran que los datos persisten entre arranques (la API recrea las tablas en cada arranque). También se corrigió el README: la justificación de MariaDB (9), el reintento de conexión
a la base (11.2: lo hace Docker, no Spring), el nombre «Vendedor» en 3.3, el título de la sección 4, el razonamiento de seguridad de la
sesión y de comunicación eficiente (12.8), RNF-07 y el estado de la rúbrica (12.2).

Siguen como limitaciones conocidas (11.5): el token de acceso no se puede revocar (dura 15 minutos), no hay límite de intentos de login, el
cambio de rol rige al renovar, la rotación no tiene margen de gracia, `ddl-auto: create-drop` no tiene migraciones y el correlativo de la
boleta se calcula leyendo la última (sus choques se reintentan). Fuera del código no queda nada pendiente: los documentos y sus pantallazos están hechos (12.1).
