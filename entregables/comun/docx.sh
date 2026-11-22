#!/usr/bin/env bash
# Convierte un documento en Markdown en .docx y .pdf con la pagina de una plantilla del curso. Lo usan
# los generar.sh de cada entregable, que lo llaman desde su propia carpeta:
#
#   ../comun/docx.sh <documento.md> <plantilla.docx> <nombre>   -> salida/<nombre>.docx y .pdf
#
# Requiere pandoc 3, LibreOffice (con su modulo uno de Python), lxml para Python e Inkscape (solo si se
# edita un .svg de img/).
#
# Los estilos salen del documento de referencia de pandoc, que ya usa la tipografia de las plantillas del
# curso (Aptos); de la plantilla se toman el tamano de pagina (A4) y los margenes. Los estilos de la
# plantilla no sirven tal cual: le faltan los de tablas y listas que usa pandoc.
set -euo pipefail

if [ $# -ne 3 ]; then
	echo "Uso: $0 <documento.md> <plantilla.docx> <nombre>" >&2
	exit 2
fi
DOCUMENTO=$1
PLANTILLA=$2
NOMBRE=$3
COMUN="$(cd "$(dirname "$0")" && pwd)"
mkdir -p salida

# 1. Un diagrama editado se vuelve a exportar (el .png es el que entra al documento).
shopt -s nullglob
for svg in img/*.svg; do
	png="${svg%.svg}.png"
	if [ ! -f "$png" ] || [ "$svg" -nt "$png" ]; then
		inkscape "$svg" --export-type=png --export-filename="$png" --export-dpi=144 >/dev/null 2>&1
	fi
done
shopt -u nullglob

# 2. Documento de referencia: el de pandoc con la pagina de la plantilla.
pandoc --print-default-data-file reference.docx > salida/referencia-pandoc.docx
python3 - "$PLANTILLA" <<'PY'
import re, sys, zipfile

with zipfile.ZipFile(sys.argv[1]) as plantilla:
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

# 3. El .docx. Si el documento trae un indice, va como campo en el Markdown: Word lo actualiza al abrir
#    el archivo y el paso 4 al exportar el PDF.
pandoc "$DOCUMENTO" \
	--from markdown \
	--reference-doc=salida/referencia.docx \
	--resource-path=. \
	-o "salida/$NOMBRE.docx"

# Retoques del ZIP:
# - sin entradas de carpeta (Word rechaza a veces un .docx que las trae);
# - con el tipo PNG declarado por extension, ademas de las declaraciones por archivo que pone pandoc;
# - con un borde negro de 1 px en cada imagen, como pide la pauta de evidencias del curso. Pandoc ya
#   dibuja un contorno de 9525 EMU (0,75 pt, 1 px a 96 ppp), pero sin color;
# - con cada figura en formato APA (un parrafo «**Figura N**», su titulo, la imagen y la «Nota: ...»)
#   en una misma pagina, para que el rotulo no quede al pie de una y la imagen en la siguiente.
python3 - "salida/$NOMBRE.docx" <<'PY'
import os, re, sys, zipfile
from lxml import etree

SIN_BORDE = b'<a:ln w="9525"><a:noFill />'
BORDE_NEGRO = b'<a:ln w="9525"><a:solidFill><a:srgbClr val="000000" /></a:solidFill>'
W = "{http://schemas.openxmlformats.org/wordprocessingml/2006/main}"


def texto(parrafo):
    return "".join(parrafo.itertext()).strip()


def mantener_con_siguiente(parrafo):
    ppr = parrafo.find(W + "pPr")
    if ppr is None:
        ppr = etree.Element(W + "pPr")
        parrafo.insert(0, ppr)
    if ppr.find(W + "keepNext") is None:
        # El esquema pide keepNext justo despues de pStyle.
        estilo = ppr.find(W + "pStyle")
        if estilo is None:
            ppr.insert(0, etree.Element(W + "keepNext"))
        else:
            estilo.addnext(etree.Element(W + "keepNext"))


def mantener_figuras(datos):
    """Une a la imagen su rotulo y su titulo, y la imagen a su nota. Sin figuras APA no toca el XML."""
    raiz = etree.fromstring(datos)
    cuerpo = list(raiz.find(W + "body"))
    figuras = 0
    for i, parrafo in enumerate(cuerpo[:-2]):
        if parrafo.tag != W + "p" or not re.fullmatch(r"Figura \d+", texto(parrafo)):
            continue
        figuras += 1
        mantener_con_siguiente(parrafo)
        mantener_con_siguiente(cuerpo[i + 1])
        imagen, nota = cuerpo[i + 2], cuerpo[i + 3] if i + 3 < len(cuerpo) else None
        if imagen.find(".//" + W + "drawing") is not None and nota is not None and texto(nota).startswith("Nota:"):
            mantener_con_siguiente(imagen)
    if not figuras:
        return datos
    return etree.tostring(raiz, xml_declaration=True, encoding="UTF-8", standalone=True)

ruta = sys.argv[1]
with zipfile.ZipFile(ruta) as origen:
    entradas = [(e, origen.read(e.filename)) for e in origen.infolist() if not e.filename.endswith("/")]
with zipfile.ZipFile(ruta + ".tmp", "w", zipfile.ZIP_DEFLATED) as destino:
    for entrada, datos in entradas:
        if entrada.filename == "[Content_Types].xml" and b'Extension="png"' not in datos:
            datos = datos.replace(b"<Default ", b'<Default Extension="png" ContentType="image/png"/><Default ', 1)
        if entrada.filename == "word/document.xml":
            imagenes = datos.count(b"<pic:spPr")
            if datos.count(SIN_BORDE) != imagenes:
                sys.exit(f"Se esperaban {imagenes} contornos de imagen de pandoc y hay {datos.count(SIN_BORDE)}")
            datos = mantener_figuras(datos.replace(SIN_BORDE, BORDE_NEGRO))
        destino.writestr(entrada, datos)
os.replace(ruta + ".tmp", ruta)
PY

# 4. El .pdf, con LibreOffice.
python3 "$COMUN/docx_a_pdf.py" "salida/$NOMBRE.docx" "salida/$NOMBRE.pdf"

rm -f salida/referencia-pandoc.docx
echo "Generado: salida/$NOMBRE.docx y salida/$NOMBRE.pdf"
