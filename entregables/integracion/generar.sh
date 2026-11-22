#!/usr/bin/env bash
# Genera el Documento APIs e Integracion (.docx y .pdf) a partir de integracion.md.
#
#   ./generar.sh   -> salida/Documento APIs e Integracion - Ensambla.me.docx y .pdf
#
# Requiere pandoc 3, LibreOffice (con su modulo uno de Python) e Inkscape (solo si se edita un .svg).
#
# Los estilos salen del documento de referencia de pandoc, que ya usa la tipografia de la plantilla
# del curso (Aptos); de plantilla-anexo2.docx se toman el tamano de pagina (A4) y los margenes. Los
# estilos de la plantilla no sirven tal cual: le faltan los de tablas y listas que usa pandoc.
set -euo pipefail
cd "$(dirname "$0")"

NOMBRE="Documento APIs e Integracion - Ensambla.me"
mkdir -p salida

# 1. Un diagrama editado se vuelve a exportar (el .png es el que entra al documento).
for svg in img/*.svg; do
	png="${svg%.svg}.png"
	if [ ! -f "$png" ] || [ "$svg" -nt "$png" ]; then
		inkscape "$svg" --export-type=png --export-filename="$png" --export-dpi=144 >/dev/null 2>&1
	fi
done

# 2. Documento de referencia: el de pandoc con la pagina de la plantilla.
pandoc --print-default-data-file reference.docx > salida/referencia-pandoc.docx
python3 - <<'PY'
import re, zipfile

with zipfile.ZipFile("plantilla-anexo2.docx") as plantilla:
    documento = plantilla.read("word/document.xml").decode("utf-8")
pagina = re.search(r"<w:pgSz [^>]*/>", documento).group(0) + re.search(r"<w:pgMar [^>]*/>", documento).group(0)

with zipfile.ZipFile("salida/referencia-pandoc.docx") as origen, \
        zipfile.ZipFile("salida/referencia.docx", "w", zipfile.ZIP_DEFLATED) as destino:
    for entrada in origen.infolist():
        datos = origen.read(entrada.filename)
        if entrada.filename == "word/document.xml":
            # El esquema pide pgSz y pgMar despues de footnotePr: van al final de sectPr.
            datos = datos.decode("utf-8").replace("</w:sectPr>", pagina + "</w:sectPr>", 1).encode("utf-8")
        destino.writestr(entrada, datos)
PY

# 3. El .docx. El indice va como campo en integracion.md: Word lo actualiza al abrir el archivo.
pandoc integracion.md \
	--from markdown \
	--reference-doc=salida/referencia.docx \
	--resource-path=. \
	-o "salida/$NOMBRE.docx"

# Retoques del ZIP: sin entradas de carpeta (Word rechaza a veces un .docx que las trae) y con el tipo
# PNG declarado por extension, ademas de las declaraciones por archivo que pone pandoc.
python3 - "salida/$NOMBRE.docx" <<'PY'
import os, sys, zipfile

ruta = sys.argv[1]
with zipfile.ZipFile(ruta) as origen:
    entradas = [(e, origen.read(e.filename)) for e in origen.infolist() if not e.filename.endswith("/")]
with zipfile.ZipFile(ruta + ".tmp", "w", zipfile.ZIP_DEFLATED) as destino:
    for entrada, datos in entradas:
        if entrada.filename == "[Content_Types].xml" and b'Extension="png"' not in datos:
            datos = datos.replace(b"<Default ", b'<Default Extension="png" ContentType="image/png"/><Default ', 1)
        destino.writestr(entrada, datos)
os.replace(ruta + ".tmp", ruta)
PY

# 4. El .pdf, con LibreOffice: actualiza el indice (sus numeros de pagina) y, como no trae Aptos ni
#    Consolas, usa Carlito y Liberation Mono en vez de su reemplazo por defecto (una serif). LibreOffice
#    copia la fuente del estilo de tabla en cada celda, asi que se cambia en los estilos y en el texto.
python3 - "salida/$NOMBRE.docx" "salida/$NOMBRE.pdf" <<'PY'
import os, subprocess, sys, tempfile, time
import uno
from com.sun.star.beans import PropertyValue

REEMPLAZOS = {"Aptos": "Carlito", "Aptos Display": "Carlito", "Consolas": "Liberation Mono"}

def propiedad(nombre, valor):
    p = PropertyValue()
    p.Name, p.Value = nombre, valor
    return p

def cambiar_fuentes(texto):
    parrafos = texto.createEnumeration()
    while parrafos.hasMoreElements():
        parrafo = parrafos.nextElement()
        if parrafo.supportsService("com.sun.star.text.TextTable"):
            for celda in parrafo.CellNames:
                cambiar_fuentes(parrafo.getCellByName(celda).Text)
            continue
        partes = parrafo.createEnumeration()
        while partes.hasMoreElements():
            parte = partes.nextElement()
            if parte.CharFontName in REEMPLAZOS:
                parte.CharFontName = REEMPLAZOS[parte.CharFontName]

docx, pdf = (os.path.abspath(ruta) for ruta in sys.argv[1:3])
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
        sys.exit("LibreOffice no respondio")
    escritorio = contexto.ServiceManager.createInstanceWithContext("com.sun.star.frame.Desktop", contexto)
    doc = escritorio.loadComponentFromURL(uno.systemPathToFileUrl(docx), "_blank", 0, (propiedad("Hidden", True),))

    for familia in ("ParagraphStyles", "CharacterStyles"):
        estilos = doc.StyleFamilies.getByName(familia)
        for nombre in estilos.ElementNames:
            estilo = estilos.getByName(nombre)
            if estilo.CharFontName in REEMPLAZOS:
                estilo.CharFontName = REEMPLAZOS[estilo.CharFontName]
    cambiar_fuentes(doc.Text)

    indices = doc.DocumentIndexes
    for i in range(indices.Count):
        indices.getByIndex(i).update()

    doc.storeToURL(uno.systemPathToFileUrl(pdf), (propiedad("FilterName", "writer_pdf_Export"),))
    doc.close(True)
finally:
    oficina.terminate()
    oficina.wait()
PY

rm -f salida/referencia-pandoc.docx
echo "Generado: salida/$NOMBRE.docx y salida/$NOMBRE.pdf"
