package com.clienttrack;

import com.clienttrack.auth.entity.Admin;
import com.clienttrack.auth.repository.AdminRepository;
import com.clienttrack.security.AuthCookie;
import com.clienttrack.security.CsrfHeaderFilter;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Needs a real MySQL, like PersistenceIT. Run with: mvnw test "-Dtest=*IT" */
@SpringBootTest(properties = "app.jwt.secret=test-only-secret-0123456789-abcdefghij")
@AutoConfigureMockMvc
@Transactional
class AuthFlowIT {

    private static final String PASSWORD = "correct horse battery";

    @Autowired MockMvc mvc;
    @Autowired AdminRepository admins;
    @Autowired PasswordEncoder encoder;

    private String email;

    @BeforeEach
    void createAdmin() {
        email = "it-" + UUID.randomUUID() + "@example.invalid";
        Admin admin = new Admin();
        admin.setName("Test Admin");
        admin.setEmail(email);
        admin.setPassword(encoder.encode(PASSWORD));
        admins.saveAndFlush(admin);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.header(CsrfHeaderFilter.HEADER, CsrfHeaderFilter.VALUE)
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String credentials(String email, String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
    }

    private Cookie login() throws Exception {
        var response = mvc.perform(json(post("/api/auth/login"), credentials(email.toUpperCase(), PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(email))
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andReturn().getResponse();
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains("HttpOnly", "SameSite=Strict");
        return response.getCookie(AuthCookie.NAME);
    }

    @Test
    void protectedRoutesNeedAValidToken() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/clients")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").cookie(new Cookie(AuthCookie.NAME, "forged.token.value")))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").cookie(login()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("Test Admin"));
    }

    @Test
    void thereIsNoRegistration() throws Exception {
        mvc.perform(json(post("/api/auth/register"), "{}")).andExpect(status().isUnauthorized());
    }

    @Test
    void changingDataNeedsTheCsrfHeader() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(credentials(email, PASSWORD)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_REJECTED"));
    }

    @Test
    void wrongPasswordsAreRejectedThenLocked() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(json(post("/api/auth/login"), credentials(email, "nope")))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }
        mvc.perform(json(post("/api/auth/login"), credentials(email, PASSWORD)))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void logoutRetiresTheToken() throws Exception {
        Cookie cookie = login();
        mvc.perform(post("/api/auth/logout").header(CsrfHeaderFilter.HEADER, CsrfHeaderFilter.VALUE).cookie(cookie))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").cookie(cookie)).andExpect(status().isUnauthorized());
    }

    @Test
    void passwordChangeRetiresOldTokensAndIssuesANewOne() throws Exception {
        Cookie old = login();
        mvc.perform(json(put("/api/auth/password"),
                        "{\"currentPassword\":\"wrong\",\"newPassword\":\"another long password\"}").cookie(old))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("WRONG_PASSWORD"));
        Cookie fresh = mvc.perform(json(put("/api/auth/password"),
                        "{\"currentPassword\":\"%s\",\"newPassword\":\"another long password\"}".formatted(PASSWORD))
                        .cookie(old))
                .andExpect(status().isOk()).andReturn().getResponse().getCookie(AuthCookie.NAME);
        mvc.perform(get("/api/auth/me").cookie(old)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").cookie(fresh)).andExpect(status().isOk());
    }
}
