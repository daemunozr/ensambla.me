#!/usr/bin/env bash
# Genera el Documento APIs e Integracion (.docx y .pdf) a partir de integracion.md.
#
#   ./generar.sh   -> salida/Documento APIs e Integracion - Ensambla.me.docx y .pdf
#
# El trabajo lo hace ../comun/docx.sh (ahi estan sus requisitos): de plantilla-anexo2.docx toma el tamano
# de pagina y los margenes.
set -euo pipefail
cd "$(dirname "$0")"
exec ../comun/docx.sh integracion.md plantilla-anexo2.docx "Documento APIs e Integracion - Ensambla.me"
