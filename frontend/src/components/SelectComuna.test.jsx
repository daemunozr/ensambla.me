import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it } from "vitest";
import { comunas } from "../data/datos.js";
import { useFormulario } from "../hooks/useFormulario.js";
import { reiniciarMundo } from "../testing/apiFalsa.js";
import { reglas } from "../utils/validaciones.js";
import SelectComuna from "./SelectComuna.jsx";

const DEFINICION = { comuna: [reglas.seleccion("Selecciona tu comuna.")] };

function Prueba({ inicial = { comuna: "" } }) {
	const formulario = useFormulario(inicial, DEFINICION);
	return <SelectComuna formulario={formulario} prefijo="x" />;
}

const opciones = (select) => within(select).getAllByRole("option").map((o) => o.value);

describe("SelectComuna", () => {
	beforeEach(() => {
		reiniciarMundo();
	});

	it("ofrece las 78 comunas que entrega la API, sin ninguna region", () => {
		render(<Prueba />);

		expect(comunas()).toHaveLength(78);
		expect(opciones(screen.getByLabelText(/^Comuna/))).toEqual(["", ...comunas().map((c) => c.codigo)]);
		expect(screen.queryByLabelText(/^Region/)).not.toBeInTheDocument();
	});

	it("muestra el nombre de cada comuna y guarda su codigo", async () => {
		render(<Prueba />);

		await userEvent.selectOptions(screen.getByLabelText(/^Comuna/), "vina-del-mar");

		expect(screen.getByLabelText(/^Comuna/)).toHaveValue("vina-del-mar");
		expect(screen.getByRole("option", { name: "Vina del Mar" })).toBeInTheDocument();
	});

	it("parte con el valor inicial", () => {
		render(<Prueba inicial={{ comuna: "concepcion" }} />);

		expect(screen.getByLabelText(/^Comuna/)).toHaveValue("concepcion");
	});

	it("es obligatorio y lleva su sugerencia", () => {
		render(<Prueba />);

		expect(screen.getByLabelText(/^Comuna/)).toBeRequired();
		expect(screen.getByText("Comuna de despacho.")).toBeInTheDocument();
	});

	it("dejar la comuna sin escoger muestra su error al perder el foco", async () => {
		render(<Prueba />);

		await userEvent.click(screen.getByLabelText(/^Comuna/));
		await userEvent.tab();

		expect(screen.getByText("Selecciona tu comuna.")).toBeInTheDocument();
		expect(screen.getByLabelText(/^Comuna/)).toHaveClass("is-invalid");
	});
});
