import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { Route, Routes, useLocation } from "react-router";
import { usuario, usuarios } from "../../data/datos.js";
import { baseDeDatos } from "../../testing/apiFalsa.js";
import { limpiarAlmacenamiento, renderConProviders, sesionDe } from "../../testUtils.jsx";
import FormularioUsuario from "./FormularioUsuario.jsx";

function Ubicacion() {
	const { pathname, search } = useLocation();
	return <p data-testid="ubicacion">{pathname + search}</p>;
}

function montar(ruta = "/admin/usuarios/nuevo") {
	return renderConProviders(
		<>
			<Routes>
				<Route path="/admin/usuarios/nuevo" element={<FormularioUsuario />} />
				<Route path="/admin/usuarios/:run/editar" element={<FormularioUsuario />} />
				<Route path="/admin/usuarios" element={<p>Listado</p>} />
			</Routes>
			<Ubicacion />
		</>,
		{ ruta, sesion: sesionDe(usuario("190110222")) },
	);
}

const campo = (etiqueta) => screen.getByLabelText(new RegExp(`^${etiqueta}`));
const guardar = () => userEvent.click(screen.getByRole("button", { name: "Guardar usuario" }));

async function llenarValido(cambios = {}) {
	const v = { run: "111111111", nombre: "Ana", apellidos: "Pinto Diaz", correo: "ana@gmail.com", contrasena: "ana1234", ...cambios };
	await userEvent.type(campo("RUN"), v.run);
	await userEvent.type(campo("Nombre"), v.nombre);
	await userEvent.type(campo("Apellidos"), v.apellidos);
	await userEvent.type(campo("Correo"), v.correo);
	await userEvent.type(campo("Contrasena"), v.contrasena);
	await userEvent.selectOptions(campo("Tipo de usuario"), "CLIENTE");
	await userEvent.selectOptions(campo("Comuna"), "santiago");
	await userEvent.type(campo("Direccion"), "Calle 123");
}

describe("admin / FormularioUsuario", () => {
	beforeEach(limpiarAlmacenamiento);

	describe("crear", () => {
		it("muestra el formulario vacio con el tipo de usuario como campo obligatorio (RF-11 CA3)", () => {
			montar();

			expect(screen.getByRole("heading", { level: 1, name: "Nuevo usuario" })).toBeInTheDocument();
			expect(campo("RUN")).toHaveValue("");
			expect(campo("Tipo de usuario")).toBeRequired();
			expect(campo("Fecha de nacimiento")).not.toBeRequired();
		});

		it("el select de tipo ofrece exactamente los tres roles (RF-11 CA3)", () => {
			montar();

			const opciones = [...campo("Tipo de usuario").querySelectorAll("option")].map((o) => o.textContent);
			expect(opciones).toEqual(["Selecciona un tipo", "Administrador", "Cliente", "Administrador logistico"]);
		});

		it("enviar vacio marca los campos obligatorios y no crea el usuario (RF-11 CA2)", async () => {
			montar();
			const antes = usuarios().length;

			await guardar();

			expect(screen.getAllByText("Este campo es obligatorio.").length).toBeGreaterThanOrEqual(5);
			expect(screen.getByText("Selecciona el tipo de usuario.")).toBeInTheDocument();
			expect(usuarios()).toHaveLength(antes);
		});

		it("aplica las reglas del registro: RUN, correo y contrasena (RF-11 CA2)", async () => {
			montar();

			await userEvent.type(campo("RUN"), "123456784");
			await userEvent.type(campo("Correo"), "ana@hotmail.com");
			await userEvent.type(campo("Contrasena"), "abc");

			expect(screen.getByText(/^RUN invalido/)).toBeInTheDocument();
			expect(screen.getByText(/Solo se aceptan los dominios/)).toBeInTheDocument();
			expect(screen.getByText("La contrasena debe tener entre 4 y 10 caracteres.")).toBeInTheDocument();
		});

		it("con datos validos crea el usuario y vuelve al listado con el aviso (RF-11 CA1 y CA4)", async () => {
			montar();
			await llenarValido();

			await guardar();

			await waitFor(() => expect(screen.getByTestId("ubicacion")).toHaveTextContent("/admin/usuarios?guardado=111111111"));
			expect(usuario("111111111")).toMatchObject({ nombre: "Ana", tipoUsuario: "CLIENTE", comuna: "santiago" });
		});

		it("un RUN que ya existe se rechaza y se queda en el formulario", async () => {
			montar();
			await llenarValido({ run: "190110222", correo: "otro@gmail.com" });

			await guardar();

			expect(await screen.findByRole("alert")).toHaveTextContent("Ya existe un usuario con el RUN 190110222.");
			expect(screen.getByTestId("ubicacion")).toHaveTextContent("/admin/usuarios/nuevo");
		});

		it("un correo que usa otro usuario se rechaza", async () => {
			montar();
			await llenarValido({ correo: "camila@gmail.com" });

			await guardar();

			expect(await screen.findByRole("alert")).toHaveTextContent("Ya existe un usuario con el correo camila@gmail.com.");
			expect(usuario("111111111")).toBeUndefined();
		});

		it("no hay select de region: la comuna ofrece las 78 de la API", () => {
			montar();

			expect(screen.queryByLabelText(/^Region/)).not.toBeInTheDocument();
			expect(campo("Comuna").querySelector("option[value='santiago']")).not.toBeNull();
			expect(campo("Comuna").querySelector("option[value='concepcion']")).not.toBeNull();
			expect(campo("Comuna").querySelectorAll("option")).toHaveLength(79);
		});

		it("con una comuna que la API no conoce, el servidor la rechaza y no crea el usuario", async () => {
			montar();
			await llenarValido();
			// La interfaz solo ofrece comunas validas; la API rechaza igual un codigo ajeno.
			baseDeDatos().comunas = baseDeDatos().comunas.filter((c) => c.codigo !== "santiago");

			await guardar();

			expect(await screen.findByRole("alert")).toHaveTextContent("No existe la comuna santiago.");
			expect(usuario("111111111")).toBeUndefined();
		});
	});

	describe("editar", () => {
		it("parte con los datos del usuario y no deja cambiar el RUN", () => {
			montar("/admin/usuarios/123456785/editar");

			expect(screen.getByRole("heading", { level: 1, name: "Editar Camila Soto Vera" })).toBeInTheDocument();
			expect(campo("RUN")).toHaveValue("123456785");
			expect(campo("RUN")).toHaveAttribute("readonly");
			expect(campo("Comuna")).toHaveValue("nunoa");
			expect(campo("Tipo de usuario")).toHaveValue("CLIENTE");
		});

		it("guardar refleja los cambios en el usuario (RF-11 CA1)", async () => {
			montar("/admin/usuarios/123456785/editar");

			await userEvent.selectOptions(campo("Tipo de usuario"), "LOGISTICA");
			const nombre = campo("Nombre");
			await userEvent.clear(nombre);
			await userEvent.type(nombre, "Camila Paz");
			// La API no entrega la contrasena; si se escribe una, la reemplaza.
			await userEvent.type(campo("Contrasena"), "nueva123");
			await guardar();

			await waitFor(() => expect(screen.getByTestId("ubicacion")).toHaveTextContent("/admin/usuarios?guardado=123456785"));
			expect(usuario("123456785")).toMatchObject({ nombre: "Camila Paz", tipoUsuario: "LOGISTICA" });
			expect(baseDeDatos().usuarios.find((u) => u.run === "123456785").contrasena).toBe("nueva123");
		});

		it("sin escribir contrasena guarda los cambios y conserva la actual (RF-11 CA1)", async () => {
			montar("/admin/usuarios/123456785/editar");
			const antes = baseDeDatos().usuarios.find((u) => u.run === "123456785").contrasena;

			expect(campo("Contrasena")).not.toBeRequired();
			const direccion = campo("Direccion");
			await userEvent.clear(direccion);
			await userEvent.type(direccion, "Av. Grecia 100");
			await guardar();

			await waitFor(() => expect(screen.getByTestId("ubicacion")).toHaveTextContent("/admin/usuarios?guardado=123456785"));
			expect(usuario("123456785").direccion).toBe("Av. Grecia 100");
			expect(baseDeDatos().usuarios.find((u) => u.run === "123456785").contrasena).toBe(antes);
		});

		it("un correo de otro usuario se rechaza al editar", async () => {
			montar("/admin/usuarios/123456785/editar");
			const correo = campo("Correo");

			await userEvent.clear(correo);
			await userEvent.type(correo, "matias@gmail.com");
			await userEvent.type(campo("Contrasena"), "nueva123");
			await guardar();

			expect(await screen.findByRole("alert")).toHaveTextContent("Ya existe un usuario con el correo matias@gmail.com.");
			expect(usuario("123456785").correo).toBe("camila@gmail.com");
		});

		it("en la propia cuenta el tipo de usuario no se puede cambiar", () => {
			montar("/admin/usuarios/190110222/editar");

			expect(campo("Tipo de usuario")).toBeDisabled();
			expect(campo("Tipo de usuario")).toHaveValue("ADMIN");
			expect(screen.getByText("No puedes cambiar el rol de tu propia cuenta.")).toBeInTheDocument();
		});

		it("en la cuenta de otro usuario el tipo si se puede cambiar", () => {
			montar("/admin/usuarios/123456785/editar");

			expect(campo("Tipo de usuario")).toBeEnabled();
		});

		it("un RUN que no existe avisa al abrir", () => {
			montar("/admin/usuarios/999999999/editar");

			expect(screen.getByRole("alert")).toHaveTextContent("No existe un usuario con RUN 999999999.");
		});
	});

	it("«Volver al listado» regresa sin guardar", async () => {
		montar();

		await userEvent.click(screen.getByRole("link", { name: "Volver al listado" }));

		expect(screen.getByTestId("ubicacion")).toHaveTextContent("/admin/usuarios");
	});
});
