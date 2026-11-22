#!/usr/bin/env python3
"""Toma los pantallazos del manual de usuario recorriendo la tienda con Playwright.

    python3 capturar.py [--tienda URL] [--swagger URL]   -> img/NN-nombre.png

Por defecto usa el sistema levantado con Docker (docker compose up -d --build en la raiz):
la tienda en http://localhost:8081 y Swagger en http://localhost:8080/swagger-ui.html.

Requiere Playwright para Python con Chromium (no es una dependencia del proyecto):

    python3 -m venv /tmp/pw && /tmp/pw/bin/pip install playwright
    /tmp/pw/bin/python -m playwright install chromium
    /tmp/pw/bin/python capturar.py

El recorrido cambia los datos: registra una cuenta, hace una compra y deja un producto en stock critico.
Debe correr sobre la base recien creada, con los datos de ejemplo de CargaInicial, porque cuenta con
ellos (cuentas, productos y boletas).
"""
import argparse
import re
from pathlib import Path

from playwright.sync_api import expect, sync_playwright

CARPETA = Path(__file__).resolve().parent / "img"
# 1440 px de ancho: entre 1200 y 1399 px el logo se monta sobre el primer enlace del menu.
ESCRITORIO = {"width": 1440, "height": 900}
MOVIL = {"width": 390, "height": 844}
# Idioma del navegador: sin el del sistema, Chromium muestra las fechas como mm/dd/yyyy.
IDIOMA = {"LANG": "es_CL.UTF-8", "LANGUAGE": "es_CL:es", "LC_ALL": "es_CL.UTF-8"}

ADMIN = ("admin@duoc.cl", "admin1234")
LOGISTICA = ("bodega@duoc.cl", "bodega123")
CLIENTE = ("camila@gmail.com", "cliente123")

# Marcadores numerados de la figura «Interfaz de usuario inicial»: selector y posicion del numero.
ANOTACIONES = [
    (".barra-utilidad nav", "izquierda"),
    (".navbar-brand", "izquierda"),
    (".navbar-nav", "abajo"),
    ("form[role=search]", "abajo"),
    (".boton-carrito", "abajo"),
    (".barra-categorias", "izquierda"),
    (".barra-categorias + *", "derecha"),
]

MARCAR = """
([selector, lado, numero]) => {
  const e = document.querySelector(selector);
  if (!e) throw new Error("No existe " + selector);
  const r = e.getBoundingClientRect();
  const marco = document.createElement("div");
  Object.assign(marco.style, {position: "fixed", left: r.left - 3 + "px", top: r.top - 3 + "px",
    width: r.width + 6 + "px", height: r.height + 6 + "px", border: "3px solid #d6336c",
    borderRadius: "6px", zIndex: 9998, pointerEvents: "none"});
  const n = document.createElement("div");
  n.textContent = numero;
  const x = {izquierda: r.left - 34, derecha: r.right + 6, abajo: r.left, arriba: r.left}[lado];
  const y = {izquierda: r.top, derecha: r.top, abajo: r.bottom + 6, arriba: r.top - 34}[lado];
  Object.assign(n.style, {position: "fixed", left: x + "px", top: y + "px", width: "28px", height: "28px",
    borderRadius: "50%", background: "#d6336c", color: "#fff", font: "bold 16px sans-serif",
    display: "flex", alignItems: "center", justifyContent: "center", zIndex: 9999});
  document.body.append(marco, n);
}
"""


class Capturas:
    def __init__(self, navegador, tienda):
        self.navegador = navegador
        self.tienda = tienda.rstrip("/")
        self.tomadas = []

    def contexto(self, viewport=ESCRITORIO):
        return self.navegador.new_context(viewport=viewport, locale="es-CL")

    def ir(self, pagina, ruta):
        pagina.goto(self.tienda + ruta, wait_until="networkidle")
        expect(pagina.get_by_text("Cargando…")).to_have_count(0)

    def foto(self, pagina, nombre, completa=False):
        """Captura desde el inicio de la pagina: la tienda conserva el desplazamiento al cambiar de vista."""
        pagina.wait_for_load_state("networkidle")
        pagina.evaluate("window.scrollTo(0, 0)")
        pagina.wait_for_timeout(300)  # que terminen las transiciones de Bootstrap
        ruta = CARPETA / f"{nombre}.png"
        pagina.screenshot(path=ruta, full_page=completa)
        self.tomadas.append(ruta.name)
        print("  ", ruta.name)

    def entrar(self, pagina, credenciales):
        correo, clave = credenciales
        self.ir(pagina, "/login")
        pagina.fill("#login-correo", correo)
        pagina.fill("#login-contrasena", clave)
        pagina.get_by_role("button", name="Entrar").click()
        expect(pagina).not_to_have_url(re.compile(r"/login"))
        pagina.wait_for_load_state("networkidle")


def tienda_y_cuenta(c):
    """Visitante: registro e inicio de sesion (seccion 4 del manual)."""
    ctx = c.contexto()
    p = ctx.new_page()

    c.ir(p, "/registro")
    p.get_by_role("button", name="Crear mi cuenta").click()
    c.foto(p, "04-registro-errores")

    p.fill("#registro-run", "187654327")
    p.fill("#registro-nombre", "Valentina")
    p.fill("#registro-apellidos", "Rojas Soto")
    p.fill("#registro-correo", "valentina@gmail.com")
    p.fill("#registro-contrasena", "clave1234")
    p.fill("#registro-nacimiento", "2000-05-14")
    p.select_option("#registro-region", "RM")
    p.select_option("#registro-comuna", "RM-02")
    p.fill("#registro-direccion", "Av. Providencia 1234, depto 5")
    c.foto(p, "05-registro")
    p.get_by_role("button", name="Crear mi cuenta").click()
    p.wait_for_load_state("networkidle")
    c.foto(p, "06-registro-listo")

    c.ir(p, "/login")
    p.fill("#login-correo", "camila@gmail.com")
    p.fill("#login-contrasena", "cliente123")
    c.foto(p, "07-login")
    p.fill("#login-contrasena", "otra1234")
    p.get_by_role("button", name="Entrar").click()
    expect(p.get_by_text("Correo o contrasena incorrectos.")).to_be_visible()
    c.foto(p, "08-login-error")
    ctx.close()


def cliente(c):
    """Cliente: interfaz, catalogo, armado, carrito, pago, historial y perfil (seccion 5.1)."""
    ctx = c.contexto()
    p = ctx.new_page()
    c.entrar(p, CLIENTE)

    c.ir(p, "/")
    for numero, (selector, lado) in enumerate(ANOTACIONES, start=1):
        p.evaluate(MARCAR, [selector, lado, numero])
    c.foto(p, "09-interfaz-inicial")

    c.ir(p, "/productos")
    c.foto(p, "10-catalogo")
    c.ir(p, "/productos?q=ryzen")
    c.foto(p, "11-busqueda")
    c.ir(p, "/productos?oferta=1&orden=descuento")
    c.foto(p, "12-filtros")
    c.ir(p, "/productos/CPU-R5-7600")
    c.foto(p, "13-producto")
    c.ir(p, "/categorias")
    c.foto(p, "14-categorias")
    c.ir(p, "/ofertas")
    c.foto(p, "15-ofertas")

    # Asistente por modulos: procesador y placa madre, luego se finaliza.
    c.ir(p, "/armado")
    c.foto(p, "16-armado-modo")
    p.get_by_role("button", name="Armar por modulos").click()
    p.click("label[for='opcion-CPU-R5-7600']")
    p.get_by_role("button", name="Continuar").click()
    p.click("label[for='opcion-MB-B650-PG']")
    c.foto(p, "17-armado-paso")
    p.get_by_role("button", name="Continuar").click()
    p.get_by_role("button", name="Finalizar aqui").click()
    c.foto(p, "18-armado-resumen")
    p.get_by_role("button", name="Agregar el armado al carrito").click()

    c.ir(p, "/productos/GPU-RTX4060")
    p.get_by_role("button", name="Anadir al carrito").click()
    c.ir(p, "/carrito")
    c.foto(p, "19-carrito")

    # Pago: primero una tarjeta que el emisor rechaza, despues una que aprueba.
    c.ir(p, "/checkout")
    p.fill("#checkout-tarjeta", "4000000000000002")
    p.fill("#checkout-vencimiento", "12/29")
    p.fill("#checkout-cvv", "123")
    c.foto(p, "20-checkout", completa=True)
    p.get_by_role("button", name=re.compile(r"^Pagar")).click()
    expect(p).to_have_url(re.compile(r"/pago/error"))
    c.foto(p, "21-pago-error")
    p.get_by_role("link", name="Reintentar el pago").click()
    p.fill("#checkout-tarjeta", "4242424242424242")
    p.fill("#checkout-vencimiento", "12/29")
    p.fill("#checkout-cvv", "123")
    p.get_by_role("button", name=re.compile(r"^Pagar")).click()
    expect(p).to_have_url(re.compile(r"/pago/correcto/"))
    c.foto(p, "22-pago-correcto", completa=True)
    numero = p.url.rstrip("/").rsplit("/", 1)[-1]

    c.ir(p, "/mis-compras")
    c.foto(p, "23-mis-compras")
    c.ir(p, f"/mis-compras/{numero}")
    c.foto(p, "24-mi-compra")
    c.ir(p, "/perfil")
    c.foto(p, "25-perfil")
    c.ir(p, "/blogs")
    c.foto(p, "26-blogs")
    c.ir(p, "/contacto")
    c.foto(p, "27-contacto")
    ctx.close()
    return numero


def administrador(c, numero):
    """Administrador: panel, mantenedores, ordenes y reportes (seccion 5.2)."""
    ctx = c.contexto()
    p = ctx.new_page()
    c.entrar(p, ADMIN)
    c.foto(p, "28-admin-resumen")

    c.ir(p, "/admin/productos")
    c.foto(p, "29-admin-productos")
    p.get_by_role("row", name=re.compile("PER-KB-MECH")).get_by_role("button", name="Eliminar").click()
    c.foto(p, "30-admin-eliminar")
    p.get_by_role("button", name="Cancelar").click()

    # Al bajar el stock del gabinete bajo su umbral (3), aparece en «Críticos».
    c.ir(p, "/admin/productos/CASE-ATX-MESH/editar")
    p.fill("#producto-stock", "2")
    c.foto(p, "31-admin-producto-editar")
    p.get_by_role("button", name=re.compile(r"^Guardar")).click()
    expect(p).to_have_url(re.compile(r"/admin/productos\?guardado="))

    c.ir(p, "/admin/productos/criticos")
    c.foto(p, "32-admin-criticos")
    c.ir(p, "/admin/categorias")
    c.foto(p, "33-admin-categorias")
    c.ir(p, "/admin/usuarios")
    c.foto(p, "34-admin-usuarios")
    c.ir(p, "/admin/usuarios/123456785")
    c.foto(p, "35-admin-usuario")
    c.ir(p, "/admin/usuarios/nuevo")
    p.select_option("#usuario-tipo", "LOGISTICA")
    c.foto(p, "36-admin-usuario-nuevo")
    c.ir(p, "/admin/ordenes")
    c.foto(p, "37-admin-ordenes")
    c.ir(p, f"/admin/ordenes/{numero}")
    c.foto(p, "38-admin-orden")
    c.ir(p, "/admin/reportes")
    c.foto(p, "39-admin-reportes")
    ctx.close()


def logistica(c):
    """Administrador logistico: menu reducido y acceso denegado (seccion 5.3)."""
    ctx = c.contexto()
    p = ctx.new_page()
    c.entrar(p, LOGISTICA)
    c.foto(p, "40-logistica-productos")
    c.ir(p, "/admin/usuarios")
    c.foto(p, "41-acceso-denegado")
    ctx.close()


def movil(c):
    """Vista en un telefono, con el menu desplegado (seccion 5.4)."""
    ctx = c.contexto(MOVIL)
    p = ctx.new_page()
    c.ir(p, "/")
    c.foto(p, "42-movil-inicio")
    p.get_by_role("button", name="Abrir el menu de navegacion").click()
    c.foto(p, "43-movil-menu")
    ctx.close()


def swagger(c, url):
    """Swagger UI, para comprobar la instalacion (seccion 3)."""
    ctx = c.contexto()
    p = ctx.new_page()
    p.goto(url, wait_until="networkidle")
    expect(p.get_by_text("Boletas", exact=True).first).to_be_visible()
    c.foto(p, "03-swagger")
    ctx.close()


def inicio(c):
    """La tienda recien abierta, para comprobar la instalacion (seccion 3)."""
    ctx = c.contexto()
    p = ctx.new_page()
    c.ir(p, "/")
    c.foto(p, "02-tienda")
    ctx.close()


def main():
    argumentos = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    argumentos.add_argument("--tienda", default="http://localhost:8081")
    argumentos.add_argument("--swagger", default="http://localhost:8080/swagger-ui.html")
    opciones = argumentos.parse_args()
    CARPETA.mkdir(exist_ok=True)

    with sync_playwright() as playwright:
        navegador = playwright.chromium.launch(args=["--lang=es-CL"], env=IDIOMA)
        c = Capturas(navegador, opciones.tienda)
        inicio(c)
        swagger(c, opciones.swagger)
        tienda_y_cuenta(c)
        numero = cliente(c)
        administrador(c, numero)
        logistica(c)
        movil(c)
        navegador.close()
    print(f"{len(c.tomadas)} pantallazos en {CARPETA}")


if __name__ == "__main__":
    main()
