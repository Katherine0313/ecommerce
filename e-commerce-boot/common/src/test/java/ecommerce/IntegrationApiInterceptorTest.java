package ecommerce;

import ecommerce.configuration.IntegrationApiInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IntegrationApiInterceptorTest {

    @Test
    void missingConfigurationReturns503() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = new IntegrationApiInterceptor(" ")
                .preHandle(new MockHttpServletRequest(), response, new Object());

        assertFalse(allowed);
        assertEquals(503, response.getStatus());
    }

    @Test
    void wrongTokenReturns401() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = new IntegrationApiInterceptor("secret")
                .preHandle(new MockHttpServletRequest(), response, new Object());

        assertFalse(allowed);
        assertEquals(401, response.getStatus());
    }

    @Test
    void configuredTokenAllowsRequest() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Integration-Token", "secret");
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = new IntegrationApiInterceptor("secret").preHandle(request, response, new Object());

        assertTrue(allowed);
        assertEquals(200, response.getStatus());
    }
}
