"""Exporta un .docx generado por pandoc a PDF con LibreOffice.

    python3 docx_a_pdf.py <entrada.docx> <salida.pdf>

Actualiza el indice (sus numeros de pagina) y, como LibreOffice no trae Aptos ni Consolas, usa Carlito y
Liberation Mono en vez de su reemplazo por defecto (una serif). LibreOffice copia la fuente del estilo de
tabla en cada celda, asi que se cambia en los estilos y en el texto.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from oficina import abrir, guardar, libreoffice  # noqa: E402

REEMPLAZOS = {"Aptos": "Carlito", "Aptos Display": "Carlito", "Consolas": "Liberation Mono"}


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


def main():
    docx, pdf = sys.argv[1:3]
    with libreoffice() as escritorio:
        doc = abrir(escritorio, docx)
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

        guardar(doc, pdf, "writer_pdf_Export")
        doc.close(True)


if __name__ == "__main__":
    main()
