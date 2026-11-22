"""LibreOffice sin interfaz, controlado por UNO, para los generadores de los entregables.

    from oficina import libreoffice, abrir, guardar

    with libreoffice() as escritorio:
        doc = abrir(escritorio, "plantilla.xlsx")
        ...
        guardar(doc, "salida.xlsx", "Calc MS Excel 2007 XML")
        doc.close(True)

Usa un perfil temporal, asi no choca con un LibreOffice abierto por el usuario.
"""
import os
import subprocess
import tempfile
import time
from contextlib import contextmanager

import uno
from com.sun.star.beans import PropertyValue


def propiedad(nombre, valor):
    p = PropertyValue()
    p.Name, p.Value = nombre, valor
    return p


@contextmanager
def libreoffice():
    """Arranca LibreOffice, entrega su Desktop y lo cierra al salir."""
    perfil = tempfile.mkdtemp(prefix="lo-perfil-")
    tubo = f"ensamblame{os.getpid()}"
    oficina = subprocess.Popen(["soffice", "--headless", "--invisible", "--norestore",
                                f"-env:UserInstallation=file://{perfil}", f"--accept=pipe,name={tubo};urp;"],
                               stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    try:
        local = uno.getComponentContext()
        resolutor = local.ServiceManager.createInstanceWithContext("com.sun.star.bridge.UnoUrlResolver", local)
        for _ in range(120):
            try:
                contexto = resolutor.resolve(f"uno:pipe,name={tubo};urp;StarOffice.ComponentContext")
                break
            except Exception:
                time.sleep(0.5)
        else:
            raise RuntimeError("LibreOffice no respondio")
        yield contexto.ServiceManager.createInstanceWithContext("com.sun.star.frame.Desktop", contexto)
    finally:
        oficina.terminate()
        oficina.wait()


def abrir(escritorio, ruta):
    doc = escritorio.loadComponentFromURL(uno.systemPathToFileUrl(os.path.abspath(ruta)), "_blank", 0,
                                          (propiedad("Hidden", True),))
    if doc is None:
        raise RuntimeError(f"LibreOffice no pudo abrir {ruta}")
    return doc


def guardar(doc, ruta, filtro):
    """Guarda una copia con el filtro indicado ("MS Word 2007 XML", "writer_pdf_Export", ...)."""
    doc.storeToURL(uno.systemPathToFileUrl(os.path.abspath(ruta)), (propiedad("FilterName", filtro),))
