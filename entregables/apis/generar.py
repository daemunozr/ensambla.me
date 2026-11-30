#!/usr/bin/env python3
"""Genera la Documentacion de APIs (Anexo 3) a partir de la plantilla del curso.

    ./generar.py   -> salida/Documentacion de APIs - Ensambla.me.xlsx

Requiere LibreOffice con su modulo uno de Python. Llena plantilla-anexo3.xlsx (titulo, version, fecha,
URL de la API y de Swagger) y escribe una fila por endpoint con el formato de la primera fila de ejemplo
de la plantilla. Los datos son los de la seccion 4 de ../integracion/integracion.md: si cambia un
endpoint, se cambia alla y aqui.
"""
import sys
from pathlib import Path

import uno

CARPETA = Path(__file__).resolve().parent
sys.path.insert(0, str(CARPETA.parent / "comun"))
from oficina import abrir, guardar, libreoffice  # noqa: E402

PLANTILLA = CARPETA / "plantilla-anexo3.xlsx"
SALIDA = CARPETA / "salida" / "Documentacion de APIs - Ensambla.me.xlsx"

TITULO = "Documentación de API - Ensambla.me"
VERSION = "Versión 1.1"
FECHA = "Fecha: 29/11/2026"
URL_API = "http://localhost:8080/api"
URL_SWAGGER = "http://localhost:8080/swagger-ui.html"

FILA_ENCABEZADO = 12  # titulos de las columnas (1 = fila 1 de la hoja)
FILA_MODELO = 13  # primera fila de ejemplo de la plantilla
COLUMNA_INICIAL = 3  # D

SIN_SESION = "401: Sin sesión, 403: Sin permiso"
CUALQUIER_ROL = "ADMIN, LOGISTICA, CLIENTE"

# Metodo, ruta, descripcion, datos de entrada, respuestas, publica/privada, autenticacion, roles, observaciones.
ENDPOINTS = [
    # Autenticacion
    ("POST", "/v1/auth/login", "Inicia sesión y entrega los tokens JWT",
     '{"correo": "camila@gmail.com", "contrasena": "cliente123"}',
     "200: Tokens y datos de la sesión, 400: Datos inválidos, 401: Correo o contraseña incorrectos",
     "Pública", "No", "N/A",
     "Token de acceso de 15 minutos y de renovación de 7 días. Cada inicio de sesión abre una sesión propia en "
     "el servidor. El error es el mismo si falla el correo o la contraseña."),
    ("POST", "/v1/auth/registro", "Registra una cuenta de cliente",
     '{"run": "187654327", "nombre": "Valentina", "apellidos": "Rojas Soto", "correo": "valentina@gmail.com", '
     '"contrasena": "clave1234", "fechaNacimiento": "2000-05-14", "comuna": "providencia", '
     '"direccion": "Av. Providencia 1234"}',
     "201: Creado, 400: Datos inválidos, 404: No existe la comuna, 409: RUN o correo ya registrados",
     "Pública", "No", "N/A",
     "Siempre crea el rol CLIENTE. Valida el dígito verificador del RUN, el dominio del correo y la contraseña "
     "de 4 a 10 caracteres. La comuna es uno de los códigos de GET /v1/comunas; no se guarda región."),
    ("POST", "/v1/auth/refresh", "Renueva los tokens (cada token de renovación sirve una sola vez)",
     '{"refreshToken": "eyJhbGciOiJIUzI1NiJ9..."}',
     "200: Tokens nuevos, 400: Falta el token, 401: Token inválido, vencido, que no es de renovación, ya usado "
     "o de una sesión cerrada",
     "Pública", "No", "N/A",
     "Hay que guardar el token de renovación que llega en la respuesta. Presentar uno ya usado cierra la sesión "
     "entera. El rol se vuelve a leer de la base. El frontend lo llama solo cuando una petición responde 401."),
    ("POST", "/v1/auth/logout", "Cierra la sesión: revoca el token de renovación",
     '{"refreshToken": "eyJhbGciOiJIUzI1NiJ9..."}',
     "204: Sesión cerrada, 400: Falta el token",
     "Pública", "No", "N/A",
     "Responde 204 aunque el token ya no sirviera. El token de acceso en curso sigue valiendo hasta que vence "
     "(15 minutos). El frontend lo llama al pulsar «Cerrar sesión»."),
    # Categorias
    ("GET", "/v1/categorias", "Lista las categorías", "N/A",
     "200: Éxito", "Pública", "No", "N/A",
     "«orden» es el paso de la categoría en el asistente de armado (null si no es un paso)."),
    ("GET", "/v1/categorias/{codigo}", "Obtiene una categoría", "N/A",
     "200: Éxito, 404: No encontrada", "Pública", "No", "N/A",
     "Ejemplo: /v1/categorias/cpu."),
    ("POST", "/v1/categorias", "Crea una categoría",
     '{"codigo": "monitores", "nombre": "Monitores"}',
     f"201: Creada, 400: Datos inválidos, {SIN_SESION}, 409: Código repetido",
     "Privada", "Sí", "ADMIN",
     "Código de 3 a 30 caracteres (minúsculas, números y guiones); nombre de hasta 50. La nueva no es un paso "
     "del asistente."),
    ("PUT", "/v1/categorias/{codigo}", "Edita el nombre de una categoría",
     '{"codigo": "ram", "nombre": "Memorias RAM"}',
     f"200: Actualizada, 400: Datos inválidos, {SIN_SESION}, 404: No encontrada",
     "Privada", "Sí", "ADMIN",
     "El código no cambia (manda el de la ruta) y el paso del asistente se conserva."),
    ("DELETE", "/v1/categorias/{codigo}", "Elimina una categoría", "N/A",
     f"204: Eliminada, {SIN_SESION}, 404: No encontrada, 409: Tiene productos o es un paso del asistente",
     "Privada", "Sí", "ADMIN",
     "La respuesta 204 no trae cuerpo."),
    # Productos
    ("GET", "/v1/productos", "Lista los productos",
     "Parámetros opcionales: ?categoria=cpu y ?q=ryzen (texto en el nombre o el SKU)",
     "200: Éxito", "Pública", "No", "N/A",
     "Sin filtros devuelve todos. Cada producto trae también nombreCategoria."),
    ("GET", "/v1/productos/{sku}", "Obtiene un producto", "N/A",
     "200: Éxito, 404: No encontrado", "Pública", "No", "N/A",
     "Ejemplo: /v1/productos/CPU-R5-7600."),
    ("POST", "/v1/productos", "Crea un producto",
     '{"sku": "CPU-R5-7600", "nombre": "AMD Ryzen 5 7600", "descripcion": "Procesador de 6 nucleos", '
     '"precio": 249990, "descuento": 15, "stock": 18, "stockCritico": 5, '
     '"imagen": "resources/img/productos/CPU-R5-7600.webp", "video": "", "categoria": "cpu"}',
     f"201: Creado, 400: Datos inválidos, {SIN_SESION}, 404: No existe la categoría, 409: SKU repetido",
     "Privada", "Sí", "ADMIN",
     "Precio mayor o igual a 0 con hasta 2 decimales, descuento entero de 0 a 90 y stock entero no negativo. "
     "Un entero con decimales responde 400."),
    ("PUT", "/v1/productos/{sku}", "Edita un producto", "El mismo cuerpo que al crear",
     f"200: Actualizado, 400: Datos inválidos, {SIN_SESION}, 404: No existe el producto o la categoría",
     "Privada", "Sí", "ADMIN",
     "El SKU no cambia (manda el de la ruta). Valen las mismas validaciones que al crear."),
    ("DELETE", "/v1/productos/{sku}", "Elimina un producto", "N/A",
     f"204: Eliminado, {SIN_SESION}, 404: No encontrado, 409: Figura en boletas",
     "Privada", "Sí", "ADMIN",
     "Un producto con boletas no se elimina, así la boleta conserva su detalle."),
    # Usuarios
    ("GET", "/v1/usuarios", "Lista los usuarios", "N/A",
     f"200: Éxito, {SIN_SESION}", "Privada", "Sí", "ADMIN",
     "La respuesta nunca incluye la contraseña."),
    ("GET", "/v1/usuarios/{run}", "Obtiene un usuario", "N/A",
     f"200: Éxito, {SIN_SESION}, 404: No encontrado", "Privada", "Sí", "ADMIN",
     "RUN sin puntos ni guion. Ejemplo: /v1/usuarios/123456785."),
    ("POST", "/v1/usuarios", "Crea un usuario con cualquier rol",
     'Los campos del registro más {"tipoUsuario": "LOGISTICA"}',
     f"201: Creado, 400: Datos inválidos, {SIN_SESION}, 404: No existe la comuna, 409: RUN o correo repetidos",
     "Privada", "Sí", "ADMIN",
     "tipoUsuario es ADMIN, LOGISTICA o CLIENTE. La contraseña es obligatoria al crear."),
    ("PUT", "/v1/usuarios/{run}", "Edita un usuario", "El mismo cuerpo que al crear",
     f"200: Actualizado, 400: Datos inválidos, {SIN_SESION}, 404: No existe el usuario o la comuna, "
     "409: Correo de otra cuenta o cambio del propio rol",
     "Privada", "Sí", "ADMIN",
     "El RUN no cambia (manda el de la ruta). Si la contraseña se omite o va null, se conserva la actual."),
    ("DELETE", "/v1/usuarios/{run}", "Elimina un usuario", "N/A",
     f"204: Eliminado, {SIN_SESION}, 404: No encontrado, 409: Tiene boletas o es la cuenta en sesión",
     "Privada", "Sí", "ADMIN",
     "Nadie puede eliminar su propia cuenta, así el sistema no se queda sin administrador."),
    ("GET", "/v1/usuarios/me", "Devuelve la cuenta en sesión", "N/A",
     "200: Éxito, 401: Sin sesión", "Privada", "Sí", CUALQUIER_ROL,
     "La cuenta sale del token. El frontend la pide al iniciar sesión, en «Mi perfil» y en el checkout."),
    ("PUT", "/v1/usuarios/me", "Edita la cuenta en sesión y, si se pide, su contraseña",
     '{"nombre": "Camila", "apellidos": "Soto Rojas", "correo": "camila@gmail.com", "fechaNacimiento": '
     '"2000-05-14", "comuna": "nunoa", "direccion": "Irarrazaval 2550", '
     '"contrasenaActual": "cliente123", "contrasenaNueva": "nueva1234"}',
     "200: Actualizada, 400: Datos inválidos o contraseña actual incorrecta, 401: Sin sesión, 404: No existe "
     "la comuna, 409: Correo de otra cuenta",
     "Privada", "Sí", CUALQUIER_ROL,
     "Nunca cambia el RUN ni el rol. Sin cambio de contraseña, contrasenaActual y contrasenaNueva van null."),
    # Boletas
    ("GET", "/v1/boletas", "Lista las boletas, de la más reciente a la más antigua",
     "Parámetro opcional ?usuario=123456785 (solo ADMIN y LOGISTICA)",
     f"200: Éxito, {SIN_SESION}", "Privada", "Sí", CUALQUIER_ROL,
     "ADMIN y LOGISTICA ven todas; un CLIENTE solo las suyas, aunque envíe otro usuario."),
    ("GET", "/v1/boletas/{numero}", "Obtiene una boleta con su detalle, neto, IVA y total", "N/A",
     f"200: Éxito, {SIN_SESION}, 404: No existe o no es del cliente", "Privada", "Sí", CUALQUIER_ROL,
     "A un cliente, la boleta de otra cuenta o de un invitado le responde 404. Ejemplo: "
     "/v1/boletas/ORD-2026-0001."),
    ("POST", "/v1/boletas", "Registra una compra",
     '{"nombre": "Camila Soto", "correo": "camila@gmail.com", "direccion": "Irarrazaval 2550", '
     '"comuna": "nunoa", "entrega": "DOMICILIO", "medioPago": "Tarjeta terminada en 4242", '
     '"lineas": [{"sku": "GPU-RTX4060", "cantidad": 2}]}',
     "201: Creada, 400: Datos inválidos, 401: Token inválido o vencido, 404: No existe un producto o la "
     "comuna, 409: Sin stock suficiente",
     "Pública", "Opcional", "Todos, incluido el invitado",
     "Con token, la boleta queda a nombre de la cuenta; sin token, es de invitado. Precios, envío y total los "
     "calcula el servidor en una sola transacción, que también descuenta el stock."),
    # Comunas
    ("GET", "/v1/comunas", "Lista las comunas de despacho", "N/A",
     "200: Éxito", "Pública", "No", "N/A",
     "Son 78, ordenadas por nombre, con «codigo» (el nombre en minúsculas y con guiones, como nunoa) y "
     "«nombre». El código es el que se envía en «comuna» al registrarse, editar un usuario o comprar. No hay "
     "regiones: del despacho se encarga una empresa de logística que ya las conoce."),
]


def poner_enlace(doc, celda, url):
    """Deja la URL como texto y como hiperenlace (la plantilla trae los de su ejemplo)."""
    celda.setString("")
    texto = celda.getText()
    campo = doc.createInstance("com.sun.star.text.TextField.URL")
    campo.URL = url
    campo.Representation = url
    texto.insertTextContent(texto.createTextCursor(), campo, False)
    # Alineada a la izquierda: centrada, una URL mas ancha que la columna se cortaba por ambos lados.
    celda.HoriJustify = uno.Enum("com.sun.star.table.CellHoriJustify", "LEFT")


def main():
    SALIDA.parent.mkdir(exist_ok=True)
    with libreoffice() as escritorio:
        doc = abrir(escritorio, PLANTILLA)
        hoja = doc.Sheets.getByIndex(0)

        hoja.getCellRangeByName("D2").setString(TITULO)
        hoja.getCellRangeByName("D5").setString(VERSION)
        hoja.getCellRangeByName("D6").setString(FECHA)
        poner_enlace(doc, hoja.getCellRangeByName("E8"), URL_API)
        poner_enlace(doc, hoja.getCellRangeByName("E9"), URL_SWAGGER)
        # La plantilla fija el alto del encabezado y su columna J es tan angosta que corta «Autenticación»
        # a mitad de palabra: la columna se ensancha (ancho en centesimas de milimetro) y la fila se ajusta.
        hoja.getColumns().getByIndex(9).Width = 2900
        hoja.getRows().getByIndex(FILA_ENCABEZADO - 1).OptimalHeight = True

        # Cada fila copia el formato de la primera fila de ejemplo y despues recibe sus datos. Los 25
        # endpoints cubren las 11 filas de ejemplo de la plantilla, asi que no queda ninguna.
        modelo = hoja.getCellRangeByName(f"D{FILA_MODELO}:L{FILA_MODELO}").getRangeAddress()
        inicio = FILA_MODELO - 1  # indice de fila (0 = fila 1)
        for i, valores in enumerate(ENDPOINTS):
            fila = inicio + i
            if i > 0:
                hoja.copyRange(hoja.getCellByPosition(COLUMNA_INICIAL, fila).getCellAddress(), modelo)
            for j, valor in enumerate(valores):
                hoja.getCellByPosition(COLUMNA_INICIAL + j, fila).setString(valor)
            hoja.getRows().getByIndex(fila).OptimalHeight = True

        guardar(doc, SALIDA, "Calc MS Excel 2007 XML")
        doc.close(True)
    print(f"Generado: {SALIDA.relative_to(CARPETA)} ({len(ENDPOINTS)} endpoints)")


if __name__ == "__main__":
    main()
