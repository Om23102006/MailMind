package com.mailmind.backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CorsConfigTest {

    private static final String VERCEL_ORIGIN = "https://mailmind-rho.vercel.app";
    private static final String LOCAL_ORIGIN = "http://localhost:5173";

    private CorsFilter createCorsFilter(String allowedOriginsCsv) {
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", CorsConfig.buildCorsConfiguration(allowedOriginsCsv));
        return new CorsFilter(source);
    }

    @Test
    void parseAllowedOrigins_trimsWhitespaceAndTrailingSlashes() {
        List<String> origins = CorsConfig.parseAllowedOrigins(
                " http://localhost:5173/ , https://mailmind-rho.vercel.app/ , https://mailmind-rho.vercel.app "
        );
        assertEquals(List.of(LOCAL_ORIGIN, VERCEL_ORIGIN), origins);
    }

    @Test
    void preflightRegister_allowsProductionVercelOrigin() throws Exception {
        CorsFilter filter = createCorsFilter(CorsConfig.DEFAULT_ALLOWED_ORIGINS);

        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/auth/register");
        request.addHeader("Origin", VERCEL_ORIGIN);
        request.addHeader("Access-Control-Request-Method", "POST");
        request.addHeader("Access-Control-Request-Headers", "Authorization, Content-Type");

        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(200, response.getStatus());
        assertEquals(VERCEL_ORIGIN, response.getHeader("Access-Control-Allow-Origin"));
        assertEquals("true", response.getHeader("Access-Control-Allow-Credentials"));
        String allowMethods = response.getHeader("Access-Control-Allow-Methods");
        assertNotNull(allowMethods);
        assertTrue(allowMethods.contains("POST"));
        String allowHeaders = response.getHeader("Access-Control-Allow-Headers");
        assertNotNull(allowHeaders);
        assertTrue(allowHeaders.toLowerCase().contains("authorization"));
        assertTrue(allowHeaders.toLowerCase().contains("content-type"));
    }

    @Test
    void preflightRegister_preservesLocalhostSupport() throws Exception {
        CorsFilter filter = createCorsFilter(CorsConfig.DEFAULT_ALLOWED_ORIGINS);

        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/auth/register");
        request.addHeader("Origin", LOCAL_ORIGIN);
        request.addHeader("Access-Control-Request-Method", "POST");
        request.addHeader("Access-Control-Request-Headers", "Content-Type");

        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(200, response.getStatus());
        assertEquals(LOCAL_ORIGIN, response.getHeader("Access-Control-Allow-Origin"));
    }

    @Test
    void preflightRegister_rejectsUntrustedOrigin() throws Exception {
        CorsFilter filter = createCorsFilter(CorsConfig.DEFAULT_ALLOWED_ORIGINS);

        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/auth/register");
        request.addHeader("Origin", "https://untrusted.example.com");
        request.addHeader("Access-Control-Request-Method", "POST");

        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(403, response.getStatus());
        assertNull(response.getHeader("Access-Control-Allow-Origin"));
    }
}
