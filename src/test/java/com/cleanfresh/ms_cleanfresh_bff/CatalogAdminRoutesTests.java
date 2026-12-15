package com.cleanfresh.ms_cleanfresh_bff;

import com.cleanfresh.ms_cleanfresh_bff.dto.OrderResponse;
import com.cleanfresh.ms_cleanfresh_bff.dto.ServiceResponse;
import com.cleanfresh.ms_cleanfresh_bff.repository.CatalogRepository;
import com.cleanfresh.ms_cleanfresh_bff.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Specs 048 y 050: crear, editar y eliminar servicios y fijar sus cupos es solo del Admin, y el BFF le entrega al
 * frontend el código y el motivo de los errores de catalog y de orders (409 sin cupos o salto de estado no permitido, 503).
 */
@SpringBootTest(properties = {
		"COGNITO_ISSUER_URI=https://cognito.invalid/pool",
		"COGNITO_CLIENT_ID=test-client"
})
@AutoConfigureMockMvc
class CatalogAdminRoutesTests {

	private static final String SERVICIO = """
			{"nombre":"Prueba","descripcion":"x","precio":1000,"duracionHoras":1,"disponible":true,
			 "sucursales":{"Providencia":true},"cupos":{"Providencia":5}}""";

	@Autowired
	MockMvc mockMvc;

	@MockitoBean
	JwtDecoder jwtDecoder;

	@MockitoBean
	CatalogRepository catalogRepository;

	@MockitoBean
	OrderRepository orderRepository;

	private static org.springframework.test.web.servlet.request.RequestPostProcessor rol(String rol) {
		return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + rol)).jwt(j -> j.claim("username", rol.toLowerCase() + "-uuid"));
	}

	private static ServiceResponse servicio() {
		return new ServiceResponse(9L, "Prueba", "x", 1000.0, 1.0, true, Map.of("Providencia", true), Map.of("Providencia", 5));
	}

	private static HttpClientErrorException conflicto(String mensaje) {
		return HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflict", new HttpHeaders(),
				("{\"status\":409,\"message\":\"" + mensaje + "\"}").getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
	}

	// ---------- quién puede modificar el catálogo ----------

	@Test
	void sinTokenResponde401() throws Exception {
		mockMvc.perform(post("/api/catalog").contentType(MediaType.APPLICATION_JSON).content(SERVICIO).with(csrf()))
				.andExpect(status().isUnauthorized());
		verify(catalogRepository, never()).create(any());
	}

	@Test
	void operadorYClienteNoPuedenCrearEditarEliminarNiFijarCupos() throws Exception {
		for (String r : new String[] {"Operador", "Cliente"}) {
			mockMvc.perform(post("/api/catalog").with(rol(r)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(SERVICIO))
					.andExpect(status().isForbidden());
			mockMvc.perform(put("/api/catalog/9").with(rol(r)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(SERVICIO))
					.andExpect(status().isForbidden());
			mockMvc.perform(delete("/api/catalog/9").with(rol(r)).with(csrf())).andExpect(status().isForbidden());
			mockMvc.perform(put("/api/catalog/9/stock").with(rol(r)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
							.content("{\"sucursal\":\"Providencia\",\"cupos\":3}"))
					.andExpect(status().isForbidden());
		}
		verify(catalogRepository, never()).create(any());
		verify(catalogRepository, never()).update(anyLong(), any());
		verify(catalogRepository, never()).delete(anyLong());
		verify(catalogRepository, never()).updateStock(anyLong(), any());
	}

	@Test
	void todosLosRolesSiguenLeyendoElCatalogoConSusCupos() throws Exception {
		given(catalogRepository.findAll()).willReturn(java.util.List.of(servicio()));

		for (String r : new String[] {"Admin", "Operador", "Cliente"}) {
			mockMvc.perform(get("/api/catalog").with(rol(r)))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$[0].cupos.Providencia").value(5));
		}
	}

	// ---------- lo que hace el Admin ----------

	@Test
	void elAdminCreaEditaFijaCuposYElimina() throws Exception {
		given(catalogRepository.create(any())).willReturn(servicio());
		// editar parte del servicio actual (Spec 051: lo que no se manda se conserva)
		given(catalogRepository.findById(anyLong())).willReturn(servicio());
		given(catalogRepository.update(anyLong(), any())).willReturn(servicio());
		given(catalogRepository.updateStock(anyLong(), any())).willReturn(servicio());

		mockMvc.perform(post("/api/catalog").with(rol("Admin")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(SERVICIO))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(9));
		mockMvc.perform(put("/api/catalog/9").with(rol("Admin")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(SERVICIO))
				.andExpect(status().isOk());
		mockMvc.perform(put("/api/catalog/9/stock").with(rol("Admin")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
						.content("{\"sucursal\":\"Providencia\",\"cupos\":3}"))
				.andExpect(status().isOk());
		mockMvc.perform(delete("/api/catalog/9").with(rol("Admin")).with(csrf())).andExpect(status().isNoContent());
		verify(catalogRepository).delete(9L);
	}

	@Test
	void unNombreRepetidoLlegaComo409ConSuMotivo() throws Exception {
		given(catalogRepository.create(any())).willThrow(conflicto("Ya existe un servicio llamado Prueba"));

		mockMvc.perform(post("/api/catalog").with(rol("Admin")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(SERVICIO))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value("Ya existe un servicio llamado Prueba"));
	}

	@Test
	void unServicioQueNoExisteLlegaComo404() throws Exception {
		given(catalogRepository.updateStock(anyLong(), any())).willThrow(
				HttpClientErrorException.create(HttpStatus.NOT_FOUND, "Not Found", new HttpHeaders(), new byte[0], StandardCharsets.UTF_8));

		mockMvc.perform(put("/api/catalog/99/stock").with(rol("Admin")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
						.content("{\"sucursal\":\"Providencia\",\"cupos\":3}"))
				.andExpect(status().isNotFound());
	}

	@Test
	void conElCatalogoCaidoElAdminRecibe503() throws Exception {
		given(catalogRepository.create(any())).willThrow(new ResourceAccessException("conexión rechazada"));

		mockMvc.perform(post("/api/catalog").with(rol("Admin")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(SERVICIO))
				.andExpect(status().isServiceUnavailable());
	}

	// ---------- cambio de estado (orders): 409 y 503 con su motivo ----------

	@Test
	void unSaltoDeEstadoNoPermitidoLlegaComo409ConSuMotivo() throws Exception {
		given(orderRepository.updateEstado("ORD-0020", "DESPACHADO"))
				.willThrow(conflicto("No se puede pasar la orden ORD-0020 de CREADO a DESPACHADO"));

		mockMvc.perform(put("/api/orders/ORD-0020/estado").with(rol("Admin")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
						.content("{\"estado\":\"DESPACHADO\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value("No se puede pasar la orden ORD-0020 de CREADO a DESPACHADO"));
	}

	@Test
	void sinCuposAceptarLlegaComo409ConSuMotivo() throws Exception {
		given(orderRepository.updateEstado("ORD-0021", "ACEPTADO"))
				.willThrow(conflicto("Sin cupos de Planchado en Providencia"));

		mockMvc.perform(put("/api/orders/ORD-0021/estado").with(rol("Admin")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
						.content("{\"estado\":\"ACEPTADO\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value("Sin cupos de Planchado en Providencia"));
	}

	@Test
	void conElCatalogoCaidoAceptarLlegaComo503() throws Exception {
		given(orderRepository.updateEstado(anyString(), anyString())).willThrow(HttpServerErrorException.create(
				HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable", new HttpHeaders(),
				"{\"message\":\"El catálogo no está disponible: no se pudo actualizar el stock\"}".getBytes(StandardCharsets.UTF_8),
				StandardCharsets.UTF_8));

		mockMvc.perform(put("/api/orders/ORD-0022/estado").with(rol("Admin")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
						.content("{\"estado\":\"ACEPTADO\"}"))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.message").value("El catálogo no está disponible: no se pudo actualizar el stock"));
	}

	@SuppressWarnings("unused")
	private static OrderResponse orden() {
		return new OrderResponse(1L, "ORD-0020", "ana-uuid", "Planchado", "CREADO", "2026-12-14", 9500.0, "Providencia");
	}
}
