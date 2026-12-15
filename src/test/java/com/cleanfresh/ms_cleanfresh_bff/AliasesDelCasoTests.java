package com.cleanfresh.ms_cleanfresh_bff;

import com.cleanfresh.ms_cleanfresh_bff.dto.OrderResponse;
import com.cleanfresh.ms_cleanfresh_bff.dto.ServiceRequest;
import com.cleanfresh.ms_cleanfresh_bff.dto.ServiceResponse;
import com.cleanfresh.ms_cleanfresh_bff.repository.AuditoriaRepository;
import com.cleanfresh.ms_cleanfresh_bff.repository.CatalogRepository;
import com.cleanfresh.ms_cleanfresh_bff.repository.OrderRepository;
import com.cleanfresh.ms_cleanfresh_bff.repository.ReportesRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
 * Spec 051: las rutas de ejemplo del caso del profesor (PUT /api/orders/{id}/status, GET /api/orders?status=&from=&to=,
 * /api/catalog/products, /api/report/kpis, /api/report/top-products y /api/audit) funcionan además de las del proyecto,
 * con los mismos permisos por rol.
 */
@SpringBootTest(properties = {
		"COGNITO_ISSUER_URI=https://cognito.invalid/pool",
		"COGNITO_CLIENT_ID=test-client"
})
@AutoConfigureMockMvc
class AliasesDelCasoTests {

	@Autowired
	MockMvc mockMvc;

	@MockitoBean
	JwtDecoder jwtDecoder;

	@MockitoBean
	OrderRepository orderRepository;

	@MockitoBean
	CatalogRepository catalogRepository;

	@MockitoBean
	ReportesRepository reportesRepository;

	@MockitoBean
	AuditoriaRepository auditoriaRepository;

	private static org.springframework.test.web.servlet.request.RequestPostProcessor rol(String rol) {
		return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + rol)).jwt(j -> j.claim("username", rol.toLowerCase() + "-uuid"));
	}

	private static OrderResponse orden(long id, String estado, String fecha) {
		return new OrderResponse(id, String.format("ORD-%04d", id), "ana-uuid", "Planchado", estado, fecha, 9500.0, "Providencia");
	}

	private void conOrdenes() {
		given(orderRepository.findAll()).willReturn(List.of(
				orden(1, "CREADO", "2026-12-10"),
				orden(2, "EN_PREPARACION", "2026-12-12"),
				orden(3, "EN_PREPARACION", "2026-12-14"),
				orden(4, "ENTREGADO", "2026-12-15")));
	}

	// ---------- órdenes: filtros ----------

	@Test
	void elEstadoDelFiltroSeAceptaConTildeYEspacios() throws Exception {
		conOrdenes();

		mockMvc.perform(get("/api/orders").param("status", "EN_PREPARACIÓN").with(rol("Admin")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].numeroOrden").value("ORD-0002"));
		mockMvc.perform(get("/api/orders").param("status", "en preparacion").with(rol("Admin")))
				.andExpect(jsonPath("$.length()").value(2));
	}

	@Test
	void elRangoDeFechasIncluyeSusExtremos() throws Exception {
		conOrdenes();

		mockMvc.perform(get("/api/orders").param("from", "2026-12-12").param("to", "2026-12-14").with(rol("Admin")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].numeroOrden").value("ORD-0002"))
				.andExpect(jsonPath("$[1].numeroOrden").value("ORD-0003"));
		// la fecha también puede traer hora: se usa el día
		mockMvc.perform(get("/api/orders").param("from", "2026-12-15T08:30:00Z").with(rol("Admin")))
				.andExpect(jsonPath("$.length()").value(1));
	}

	@Test
	void losFiltrosSeCombinanYSinFiltrosSiguenDevolviendoTodo() throws Exception {
		conOrdenes();

		mockMvc.perform(get("/api/orders").param("status", "EN_PREPARACION").param("from", "2026-12-13").with(rol("Admin")))
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].numeroOrden").value("ORD-0003"));
		mockMvc.perform(get("/api/orders").with(rol("Admin"))).andExpect(jsonPath("$.length()").value(4));
	}

	@Test
	void unaFechaInvalidaOUnRangoAlReves400() throws Exception {
		conOrdenes();

		mockMvc.perform(get("/api/orders").param("from", "ayer").with(rol("Admin"))).andExpect(status().isBadRequest());
		mockMvc.perform(get("/api/orders").param("from", "2026-12-20").param("to", "2026-12-01").with(rol("Admin")))
				.andExpect(status().isBadRequest());
	}

	// ---------- órdenes: por id y estado ----------

	@Test
	void unaOrdenSeBuscaPorSuNumeroOPorSuIdYSiNoExiste404() throws Exception {
		conOrdenes();
		given(orderRepository.findById(2L)).willReturn(orden(2, "EN_PREPARACION", "2026-12-12"));

		mockMvc.perform(get("/api/orders/ORD-0003").with(rol("Admin")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.numeroOrden").value("ORD-0003"));
		mockMvc.perform(get("/api/orders/2").with(rol("Admin")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.numeroOrden").value("ORD-0002"));
		mockMvc.perform(get("/api/orders/ORD-9999").with(rol("Admin"))).andExpect(status().isNotFound());
	}

	@Test
	void laRutaStatusCambiaElEstadoConElCuerpoDelCaso() throws Exception {
		given(orderRepository.updateEstado("ORD-0002", "EN_PREPARACION")).willReturn(orden(2, "EN_PREPARACION", "2026-12-12"));

		mockMvc.perform(put("/api/orders/ORD-0002/status").with(rol("Admin")).with(csrf())
						.contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"EN_PREPARACIÓN\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("EN_PREPARACION"));
		verify(orderRepository).updateEstado("ORD-0002", "EN_PREPARACION");
	}

	@Test
	void laRutaStatusAceptaElIdNumericoYLaRutaDeSiempreSigueIgual() throws Exception {
		given(orderRepository.findById(7L)).willReturn(orden(7, "CREADO", "2026-12-12"));
		given(orderRepository.updateEstado("ORD-0007", "ACEPTADO")).willReturn(orden(7, "ACEPTADO", "2026-12-12"));

		mockMvc.perform(put("/api/orders/7/status").with(rol("Admin")).with(csrf())
						.contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"aceptado\"}"))
				.andExpect(status().isOk());
		mockMvc.perform(put("/api/orders/ORD-0007/estado").with(rol("Admin")).with(csrf())
						.contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"ACEPTADO\"}"))
				.andExpect(status().isOk());
	}

	@Test
	void elClienteNoPuedeCambiarEstadosPorLaRutaStatus() throws Exception {
		mockMvc.perform(put("/api/orders/ORD-0002/status").with(rol("Cliente")).with(csrf())
						.contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ACEPTADO\"}"))
				.andExpect(status().isForbidden());
		verify(orderRepository, never()).updateEstado(anyString(), anyString());
	}

	// ---------- catálogo: /products ----------

	private static ServiceResponse servicio() {
		return new ServiceResponse(9L, "Planchado", "Planchado de prendas", 15000.0, 1.0, true,
				Map.of("Providencia", true, "Maipú", true), Map.of("Providencia", 20, "Maipú", 20));
	}

	@Test
	void productsListaElCatalogoParaTodosLosRoles() throws Exception {
		given(catalogRepository.findAll()).willReturn(List.of(servicio()));

		for (String r : new String[] {"Admin", "Operador", "Cliente"}) {
			mockMvc.perform(get("/api/catalog/products").with(rol(r)))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$[0].nombre").value("Planchado"));
		}
	}

	@Test
	void unPutConSoloPrecioYStockConservaElRestoYAplicaElStockATodasLasSucursales() throws Exception {
		given(catalogRepository.findById(9L)).willReturn(servicio());
		given(catalogRepository.update(anyLong(), any())).willReturn(servicio());

		mockMvc.perform(put("/api/catalog/products/9").with(rol("Admin")).with(csrf())
						.contentType(MediaType.APPLICATION_JSON).content("{\"precio\":18000,\"stock\":4}"))
				.andExpect(status().isOk());

		ArgumentCaptor<ServiceRequest> enviado = ArgumentCaptor.forClass(ServiceRequest.class);
		verify(catalogRepository).update(anyLong(), enviado.capture());
		ServiceRequest r = enviado.getValue();
		assertEquals(18000.0, r.precio());
		assertEquals("Planchado", r.nombre());
		assertEquals("Planchado de prendas", r.descripcion());
		assertEquals(1.0, r.duracionHoras());
		assertEquals(Map.of("Providencia", 4, "Maipú", 4), r.cupos());
		assertEquals(Map.of("Providencia", true, "Maipú", true), r.sucursales());
	}

	@Test
	void unPutConCuposPorSucursalYSinNadaMasSoloCambiaEsosCupos() throws Exception {
		given(catalogRepository.findById(9L)).willReturn(servicio());
		given(catalogRepository.update(anyLong(), any())).willReturn(servicio());

		mockMvc.perform(put("/api/catalog/products/9").with(rol("Admin")).with(csrf())
						.contentType(MediaType.APPLICATION_JSON).content("{\"cupos\":{\"Providencia\":1,\"Maipú\":2}}"))
				.andExpect(status().isOk());

		ArgumentCaptor<ServiceRequest> enviado = ArgumentCaptor.forClass(ServiceRequest.class);
		verify(catalogRepository).update(anyLong(), enviado.capture());
		assertEquals(Map.of("Providencia", 1, "Maipú", 2), enviado.getValue().cupos());
		assertEquals(15000.0, enviado.getValue().precio());
	}

	@Test
	void unServicioNuevoPorProductsConStockNumericoRecibeEseStockEnCadaSucursal() throws Exception {
		given(catalogRepository.create(any())).willReturn(servicio());

		mockMvc.perform(post("/api/catalog/products").with(rol("Admin")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"Nuevo\",\"precio\":1000,\"duracionHoras\":2,\"sucursales\":{\"Providencia\":true},\"stock\":6}"))
				.andExpect(status().isCreated());

		ArgumentCaptor<ServiceRequest> enviado = ArgumentCaptor.forClass(ServiceRequest.class);
		verify(catalogRepository).create(enviado.capture());
		assertEquals(Map.of("Providencia", 6), enviado.getValue().cupos());
	}

	@Test
	void soloElAdminModificaPorProducts() throws Exception {
		for (String r : new String[] {"Operador", "Cliente"}) {
			mockMvc.perform(post("/api/catalog/products").with(rol(r)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
					.andExpect(status().isForbidden());
			mockMvc.perform(put("/api/catalog/products/9").with(rol(r)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
					.andExpect(status().isForbidden());
			mockMvc.perform(delete("/api/catalog/products/9").with(rol(r)).with(csrf())).andExpect(status().isForbidden());
		}
		mockMvc.perform(delete("/api/catalog/products/9").with(rol("Admin")).with(csrf())).andExpect(status().isNoContent());
		verify(catalogRepository).delete(9L);
		verify(catalogRepository, never()).create(any());
	}

	// ---------- reportes: /api/report ----------

	private static ResponseEntity<String> json(String cuerpo) {
		return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(cuerpo);
	}

	@Test
	void reportKpisYTopProductsSonLasMismasConsultasQueReportes() throws Exception {
		given(reportesRepository.consultar("/kpis?range=last24h")).willReturn(json("{\"pedidos\":3}"));
		given(reportesRepository.consultar("/top-servicios?range=last7d")).willReturn(json("[{\"servicio\":\"Planchado\"}]"));
		given(reportesRepository.consultar("/ventas-por-hora?range=last1h")).willReturn(json("[]"));

		mockMvc.perform(get("/api/report/kpis").param("range", "last24h").with(rol("Admin")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.pedidos").value(3));
		mockMvc.perform(get("/api/report/top-products").param("range", "last7d").with(rol("Admin")))
				.andExpect(status().isOk()).andExpect(jsonPath("$[0].servicio").value("Planchado"));
		mockMvc.perform(get("/api/report/sales-by-hour").param("range", "last1h").with(rol("Admin")))
				.andExpect(status().isOk());
	}

	@Test
	void reportSoloLoVeElAdminYUnaRutaDesconocidaNoSeReenvia() throws Exception {
		mockMvc.perform(get("/api/report/kpis").with(rol("Operador"))).andExpect(status().isForbidden());
		mockMvc.perform(get("/api/report/kpis").with(rol("Cliente"))).andExpect(status().isForbidden());
		mockMvc.perform(get("/api/report/kpis")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/report/otra-cosa").with(rol("Admin"))).andExpect(status().isNotFound());
		verify(reportesRepository, never()).consultar(any());
	}

	// ---------- auditoría: /api/audit ----------

	@Test
	void auditTraduceLosFiltrosDelCasoALosDeAuditoria() throws Exception {
		given(auditoriaRepository.consultar(anyString())).willReturn(json("{\"total\":0}"));

		mockMvc.perform(get("/api/audit").param("user", "ana").param("from", "2026-12-01").param("to", "2026-12-15")
						.param("type", "OrderCreated").with(rol("Admin")))
				.andExpect(status().isOk());

		ArgumentCaptor<String> consulta = ArgumentCaptor.forClass(String.class);
		verify(auditoriaRepository).consultar(consulta.capture());
		String q = consulta.getValue();
		assertTrue(q.startsWith("?"), q);
		for (String parte : new String[] {"usuario=ana", "desde=2026-12-01", "hasta=2026-12-15", "tipo=OrderCreated"}) {
			assertTrue(q.contains(parte), q + " debería contener " + parte);
		}
	}

	@Test
	void auditTypesYOrdersSonLasRutasDeAuditoria() throws Exception {
		given(auditoriaRepository.consultar("/tipos")).willReturn(json("[\"OrderCreated\"]"));
		given(auditoriaRepository.consultar("/ordenes/ORD-0001")).willReturn(json("[]"));

		mockMvc.perform(get("/api/audit/types").with(rol("Admin"))).andExpect(status().isOk());
		mockMvc.perform(get("/api/audit/orders/ORD-0001").with(rol("Admin"))).andExpect(status().isOk());
		mockMvc.perform(get("/api/audit/cualquier/cosa").with(rol("Admin"))).andExpect(status().isNotFound());
	}

	@Test
	void auditDescartaLosFiltrosQueNoConoceYSoloLoVeElAdmin() throws Exception {
		given(auditoriaRepository.consultar(anyString())).willReturn(json("{}"));

		mockMvc.perform(get("/api/audit").param("usuario", "ana").param("malicioso", "1; drop").with(rol("Admin")))
				.andExpect(status().isOk());
		ArgumentCaptor<String> consulta = ArgumentCaptor.forClass(String.class);
		verify(auditoriaRepository).consultar(consulta.capture());
		assertEquals("?usuario=ana", consulta.getValue());

		mockMvc.perform(get("/api/audit").with(rol("Operador"))).andExpect(status().isForbidden());
		mockMvc.perform(get("/api/audit")).andExpect(status().isUnauthorized());
	}
}
