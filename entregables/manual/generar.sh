#!/usr/bin/env bash
# Genera el Manual de Usuario (.docx y .pdf) a partir de manual.md.
#
#   ./generar.sh   -> salida/Manual de Usuario - Ensambla.me.docx y .pdf
#
# Las capturas de img/ las toma capturar.py (ver PANTALLAZOS.md). El trabajo lo hace ../comun/docx.sh (ahi
# estan sus requisitos): de plantilla-anexo4.docx toma el tamano de pagina y los margenes.
set -euo pipefail
cd "$(dirname "$0")"
exec ../comun/docx.sh manual.md plantilla-anexo4.docx "Manual de Usuario - Ensambla.me"
