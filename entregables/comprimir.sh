#!/usr/bin/env bash
# Arma los proyectos comprimidos de la entrega a partir del ultimo commit:
#
#   entregables/comprimir.sh
#     -> entregables/comprimidos/ensamblame-frontend.zip   (frontend/ y README.md)
#     -> entregables/comprimidos/ensamblame-backend.zip    (backend/, database/ y README.md)
#
# Usa git archive, asi que solo entra lo versionado: nada de node_modules, target ni .env. Por lo mismo,
# los cambios sin commit quedan fuera; si los hay, avisa.
set -euo pipefail
cd "$(git -C "$(dirname "$0")" rev-parse --show-toplevel)"

SALIDA=entregables/comprimidos
mkdir -p "$SALIDA"

if [ -n "$(git status --porcelain)" ]; then
	echo "Aviso: hay cambios sin commit; los .zip solo traen el commit $(git rev-parse --short HEAD)." >&2
fi

comprimir() {
	local nombre=$1
	shift
	git archive --format=zip --prefix="$nombre/" -o "$SALIDA/$nombre.zip" HEAD "$@"
	echo "Generado: $SALIDA/$nombre.zip ($*)"
}

comprimir ensamblame-frontend frontend README.md
comprimir ensamblame-backend backend database README.md
