package com.clienttrack;

import com.clienttrack.security.CsrfHeaderFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Walks every mapped endpoint, so a new one cannot be left open by accident. */
@SpringBootTest(properties = "app.jwt.secret=test-only-secret-0123456789-abcdefghij")
@AutoConfigureMockMvc
class SecurityIT {

    private static final Set<String> OPEN = Set.of("POST /api/auth/login", "POST /api/auth/logout");

    @Autowired MockMvc mvc;
    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings;

    @Test
    void everyEndpointExceptLoginAndLogoutRefusesAnonymousRequests() throws Exception {
        List<String> open = new ArrayList<>();
        int checked = 0;
        for (var info : mappings.getHandlerMethods().keySet()) {
            for (String pattern : info.getPatternValues()) {
                if (!pattern.startsWith("/api/")) continue;
                for (RequestMethod method : info.getMethodsCondition().getMethods()) {
                    String name = method + " " + pattern;
                    if (OPEN.contains(name)) continue;
                    int status = mvc.perform(request(HttpMethod.valueOf(method.name()),
                                    pattern.replaceAll("\\{[^}]+}", "1"))
                                    .header(CsrfHeaderFilter.HEADER, CsrfHeaderFilter.VALUE))
                            .andReturn().getResponse().getStatus();
                    if (status != 401) open.add(name + " -> " + status);
                    checked++;
                }
            }
        }
        assertThat(checked).isGreaterThan(30);
        assertThat(open).isEmpty();
    }
}
