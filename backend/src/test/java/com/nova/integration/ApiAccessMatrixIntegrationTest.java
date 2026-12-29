package com.nova.integration;

import com.nova.support.IsolatedDatabaseSupport;
import java.util.ArrayList;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("cloud")
@EnabledIfEnvironmentVariable(named = "NOVA_ISOLATED_TEST_DATABASE", matches = "true")
class ApiAccessMatrixIntegrationTest extends IsolatedDatabaseSupport {
    @Autowired RequestMappingHandlerMapping mappings;
    @Autowired MockMvc mvc;

    @TestFactory
    Stream<DynamicTest> anonymousRequestsAndMissingInput() {
        var tests = new ArrayList<DynamicTest>();
        mappings.getHandlerMethods().forEach((mapping, handler) -> {
            for (String path : mapping.getPatternValues()) {
                if (!path.startsWith("/api/v1/")) continue;
                for (RequestMethod method : mapping.getMethodsCondition().getMethods()) {
                    String sample = path.replaceAll("\\{[^}]+}", "999999999");
                    boolean publicRoute = isPublic(method, sample);
                    tests.add(DynamicTest.dynamicTest(method + " " + path, () -> {
                        var request = request(HttpMethod.valueOf(method.name()), sample);
                        if (method == RequestMethod.POST || method == RequestMethod.PUT || method == RequestMethod.PATCH) {
                            request.contentType("application/json").content("{}");
                        }
                        int status = mvc.perform(request).andReturn().getResponse().getStatus();
                        assertTrue(status < 500, "Unexpected server error for " + method + " " + path + ": " + status);
                        if (!publicRoute) assertTrue(status == 401 || status == 403,
                                "Protected route accepted anonymous request: " + method + " " + path + ": " + status);
                    }));
                }
            }
        });
        assertTrue(tests.size() >= 100, "API mapping discovery unexpectedly returned too few routes");
        return tests.stream();
    }

    private boolean isPublic(RequestMethod method, String path) {
        return path.equals("/api/v1/health") || path.equals("/api/v1/health/ready") || path.startsWith("/api/v1/auth/")
                || path.equals("/api/v1/categories") || path.equals("/api/v1/brands")
                || path.startsWith("/api/v1/ai/advisor/") || path.equals("/api/v1/comparison/verdict")
                || path.equals("/api/v1/storefront/campaigns")
                || (method == RequestMethod.GET && path.equals("/api/v1/assistant/capabilities"))
                || (method == RequestMethod.GET && (path.equals("/api/v1/storefront/homepage")
                    || path.matches("/api/v1/storefront/sections/[^/]+/products") || path.startsWith("/api/v1/media/public/")))
                || (method == RequestMethod.POST && path.matches("/api/v1/storefront/products/[^/]+/view"))
                || (method == RequestMethod.GET && (path.equals("/api/v1/products") || path.startsWith("/api/v1/products/")
                || path.startsWith("/api/v1/comparison/shares/")));
    }
}
