package com.cleanfresh.ms_cleanfresh_bff;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Spec 049: los orígenes que pueden llamar al BFF desde el navegador salen de CORS_ALLOWED_ORIGINS (desarrollo y API Gateway). */
@SpringBootTest(properties = {
		"COGNITO_ISSUER_URI=https://cognito.invalid/pool",
		"COGNITO_CLIENT_ID=test-client",
		"cors.allowed-origins=http://localhost:3000, https://app.ejemplo.test"
})
@AutoConfigureMockMvc
class CorsOrigenesTests {

	@Autowired
	MockMvc mockMvc;

	@MockitoBean
	JwtDecoder jwtDecoder;

	private org.springframework.test.web.servlet.ResultActions preflight(String origen) throws Exception {
		return mockMvc.perform(options("/api/orders")
				.header("Origin", origen)
				.header("Access-Control-Request-Method", "PUT")
				.header("Access-Control-Request-Headers", "authorization,content-type"));
	}

	@Test
	void elOrigenDeDesarrolloSigueFuncionando() throws Exception {
		preflight("http://localhost:3000")
				.andExpect(status().isOk())
				.andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
	}

	@Test
	void elOrigenDeLaApiGatewayConfiguradoTambienEsValido() throws Exception {
		preflight("https://app.ejemplo.test")
				.andExpect(status().isOk())
				.andExpect(header().string("Access-Control-Allow-Origin", "https://app.ejemplo.test"));
	}

	@Test
	void unOrigenNoConfiguradoSeRechaza() throws Exception {
		preflight("https://sitio-malicioso.test").andExpect(status().isForbidden());
	}
}
