import { act, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { Route, Routes } from "react-router";
import { peticion } from "../../services/api.js";
import { baseDeDatos, vencerAccesos } from "../../testing/apiFalsa.js";
import {
	SESION_ADMIN,
	SESION_CLIENTE,
	SESION_LOGISTICA,
	limpiarAlmacenamiento,
	renderConProviders,
	sesionDe,
} from "../../testUtils.jsx";
import Header from "./Header.jsx";

function montar(sesion) {
	return renderConProviders(
		<>
			<Header />
			<Routes>
				<Route path="/" element={<p>Tienda publica</p>} />
				<Route path="/admin" element={<p>Panel</p>} />
			</Routes>
		</>,
		{ ruta: "/admin", sesion },
	);
}

describe("Header", () => {
	beforeEach(limpiarAlmacenamiento);

	it("sin sesion ofrece iniciar sesion y registrarse", () => {
		montar(null);

		expect(screen.getByRole("link", { name: "Iniciar sesion" })).toHaveAttribute("href", "/login");
		expect(screen.getByRole("link", { name: "Registrarse" })).toHaveAttribute("href", "/registro");
		expect(screen.queryByRole("button", { name: "Cerrar sesion" })).not.toBeInTheDocument();
	});

	it("un cliente ve su saludo y sus enlaces, sin el panel", () => {
		montar(SESION_CLIENTE);

		expect(screen.getByText("Hola, Cliente (Cliente)")).toBeInTheDocument();
		expect(screen.getByRole("link", { name: "Mi perfil" })).toBeInTheDocument();
		expect(screen.getByRole("link", { name: "Mis compras" })).toBeInTheDocument();
		expect(screen.queryByRole("link", { name: "Panel de administracion" })).not.toBeInTheDocument();
		expect(screen.queryByRole("link", { name: "Iniciar sesion" })).not.toBeInTheDocument();
	});

	it("el administrador ve el enlace al panel", () => {
		montar(SESION_ADMIN);

		expect(screen.getByRole("link", { name: "Panel de administracion" })).toHaveAttribute("href", "/admin");
		expect(screen.getByRole("link", { name: "Mis compras" })).toBeInTheDocument();
	});

	// Un administrador cambia el rol de una cuenta con la sesion abierta: el token de acceso vence, el cliente HTTP
	// renueva y la API entrega el rol nuevo. La cabecera debe reflejarlo sin recargar la pagina.
	async function renovarConRolNuevo(run, rol) {
		baseDeDatos().usuarios.find((u) => u.run === run).tipoUsuario = rol;
		vencerAccesos();
		await act(async () => {
			await peticion("GET", "/boletas");
		});
	}

	it("un cliente ascendido a administrador ve el enlace al panel al renovarse los tokens", async () => {
		montar(sesionDe(baseDeDatos().usuarios.find((u) => u.run === "123456785")));
		expect(screen.queryByRole("link", { name: "Panel de administracion" })).not.toBeInTheDocument();
		expect(screen.getByText("Hola, Camila (Cliente)")).toBeInTheDocument();

		await renovarConRolNuevo("123456785", "ADMIN");

		expect(await screen.findByRole("link", { name: "Panel de administracion" })).toHaveAttribute("href", "/admin");
		expect(screen.getByText("Hola, Camila (Administrador)")).toBeInTheDocument();
	});

	it("un administrador degradado a cliente deja de ver el enlace al panel al renovarse los tokens", async () => {
		montar(sesionDe(baseDeDatos().usuarios.find((u) => u.run === "190110222")));
		expect(screen.getByRole("link", { name: "Panel de administracion" })).toBeInTheDocument();

		await renovarConRolNuevo("190110222", "CLIENTE");

		await vi.waitFor(() => expect(screen.queryByRole("link", { name: "Panel de administracion" })).not.toBeInTheDocument());
		expect(screen.getByText("Hola, Daniel (Cliente)")).toBeInTheDocument();
	});

	it("Logistica ve su panel pero no «Mis compras», que no es parte de su rol", () => {
		montar(SESION_LOGISTICA);

		expect(screen.getByRole("link", { name: "Panel de administracion" })).toHaveAttribute("href", "/admin/productos");
		expect(screen.getByRole("link", { name: "Mi perfil" })).toBeInTheDocument();
		expect(screen.queryByRole("link", { name: "Mis compras" })).not.toBeInTheDocument();
	});

	it("cerrar sesion borra la sesion y lleva a la tienda publica", async () => {
		montar(SESION_ADMIN);

		await userEvent.click(screen.getByRole("button", { name: "Cerrar sesion" }));

		expect(await screen.findByText("Tienda publica")).toBeInTheDocument();
		expect(window.sessionStorage.getItem("sesion")).toBeNull();
		expect(screen.getByRole("link", { name: "Iniciar sesion" })).toBeInTheDocument();
	});
});
