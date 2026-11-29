import Campo from "./Campo.jsx";
import { comunas } from "../data/datos.js";

/**
 * Select de la comuna de despacho: las que entrega GET /comunas, por nombre.
 * Es lo unico geografico que se pide: del despacho se encarga una empresa de
 * logistica que ya conoce el resto de la geografia.
 *
 * formulario es el objeto de useFormulario; prefijo arma el id del campo.
 */
export default function SelectComuna({ formulario, prefijo, className = "col-12 col-md-4" }) {
	const { registrar, estado, errores } = formulario;

	return (
		<Campo
			como="select"
			className={className}
			id={`${prefijo}-comuna`}
			etiqueta="Comuna"
			obligatorio
			autoComplete="address-level2"
			sugerencia="Comuna de despacho."
			error={errores.comuna}
			estado={estado("comuna")}
			{...registrar("comuna")}
		>
			<option value="">Selecciona una comuna</option>
			{comunas().map((c) => (
				<option key={c.codigo} value={c.codigo}>
					{c.nombre}
				</option>
			))}
		</Campo>
	);
}
