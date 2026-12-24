package com.clienttrack;

import com.clienttrack.auth.entity.Admin;
import com.clienttrack.auth.repository.AdminRepository;
import com.clienttrack.client.entity.Client;
import com.clienttrack.client.repository.ClientRepository;
import com.clienttrack.security.AdminPrincipal;
import com.clienttrack.security.CsrfHeaderFilter;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"app.jwt.secret=test-only-secret-0123456789-abcdefghij",
        "app.storage.root=target/test-uploads"})
@AutoConfigureMockMvc
@Transactional
class PaymentFlowIT {

    private static final byte[] PDF = "%PDF-1.4 test".getBytes();

    @Autowired MockMvc mvc;
    @Autowired AdminRepository admins;
    @Autowired ClientRepository clients;

    private RequestPostProcessor signedIn;
    private long clientId;

    @BeforeEach
    void setUp() {
        Admin admin = new Admin();
        admin.setName("Test Admin");
        admin.setEmail("pay-" + UUID.randomUUID() + "@example.invalid");
        admin.setPassword("unused");
        admins.saveAndFlush(admin);
        signedIn = authentication(UsernamePasswordAuthenticationToken.authenticated(
                new AdminPrincipal(admin.getId(), admin.getEmail(), admin.getName()), null,
                AuthorityUtils.createAuthorityList("ROLE_ADMIN")));
        Client client = new Client();
        client.setFullName("Pay Test");
        client.setPhone("9000000000");
        client.setRegistrationDate(LocalDate.now());
        client.setAgreedAmount(new BigDecimal("1000.00"));
        clientId = clients.saveAndFlush(client).getId();
    }

    private ResultActions pay(String amount, String key, byte[] file) throws Exception {
        String body = "{\"clientId\":%d,\"amount\":%s,\"paymentDate\":\"%s\",\"paymentMethod\":\"UPI\"}"
                .formatted(clientId, amount, LocalDate.now());
        var request = multipart("/api/payments")
                .file(new MockMultipartFile("payment", "", "application/json", body.getBytes()));
        if (file != null) {
            request.file(new MockMultipartFile("files", "../receipt.pdf", "application/pdf", file));
        }
        return mvc.perform(request.header("Idempotency-Key", key)
                .header(CsrfHeaderFilter.HEADER, CsrfHeaderFilter.VALUE).with(signedIn));
    }

    private ResultActions send(HttpMethod method, String url, String body) throws Exception {
        return mvc.perform(request(method, url).header(CsrfHeaderFilter.HEADER, CsrfHeaderFilter.VALUE)
                .contentType(MediaType.APPLICATION_JSON).content(body).with(signedIn));
    }

    private void expectReceived(double amount) throws Exception {
        mvc.perform(get("/api/clients/" + clientId + "/summary").with(signedIn))
                .andExpect(jsonPath("$.data.received").value(amount));
    }

    private static String correction(String amount, long version) {
        return ("{\"amount\":%s,\"paymentDate\":\"%s\",\"paymentMethod\":\"CASH\",\"version\":%d,"
                + "\"reason\":\"typo\"}").formatted(amount, LocalDate.now(), version);
    }

    @Test
    void rejectsMissingOrBadProofAndOverpayment() throws Exception {
        pay("100", "a", null).andExpect(jsonPath("$.code").value("PROOF_REQUIRED"));
        pay("100", "b", "<html>".getBytes()).andExpect(jsonPath("$.code").value("INVALID_FILE"));
        pay("1000.01", "c", PDF).andExpect(jsonPath("$.code").value("OVERPAYMENT"));
        pay("0", "d", PDF).andExpect(status().isBadRequest());
        expectReceived(0.0);
    }

    @Test
    void recordsOnceThenCorrectsAndReverses() throws Exception {
        String json = pay("400", "same", PDF).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.attachments[0].fileName").value("receipt.pdf"))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(json, "$.data.id");
        int version = JsonPath.read(json, "$.data.version");
        int file = JsonPath.read(json, "$.data.attachments[0].id");
        pay("400", "same", PDF).andExpect(jsonPath("$.data.id").value(id));
        pay("500", "same", PDF).andExpect(status().isConflict());
        expectReceived(400.0);

        mvc.perform(get("/api/attachments/" + file + "?download=true").with(signedIn))
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("attachment")));
        mvc.perform(get("/api/attachments/" + file)).andExpect(status().isUnauthorized());

        String url = "/api/payments/" + id;
        send(HttpMethod.PUT, url, correction("1001", version)).andExpect(jsonPath("$.code").value("OVERPAYMENT"));
        send(HttpMethod.PUT, url, correction("1000", version + 5)).andExpect(status().isConflict());
        json = send(HttpMethod.PUT, url, correction("1000", version)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        expectReceived(1000.0);

        int corrected = JsonPath.read(json, "$.data.version");
        send(HttpMethod.POST, url + "/reverse", "{\"version\":%d,\"reason\":\"bounced\"}".formatted(corrected))
                .andExpect(jsonPath("$.data.status").value("REVERSED"));
        expectReceived(0.0);
        send(HttpMethod.PUT, url, correction("5", corrected + 1)).andExpect(jsonPath("$.code").value("ALREADY_REVERSED"));
        mvc.perform(get(url + "/audit").with(signedIn)).andExpect(jsonPath("$.data.length()").value(3));
        mvc.perform(get("/api/clients/" + clientId + "/payments").with(signedIn))
                .andExpect(jsonPath("$.meta.totalElements").value(1));
    }

    @Test
    void proofFilesCanBeAddedReplacedAndRemoved() throws Exception {
        String json = pay("100", "files", PDF).andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(json, "$.data.id");
        int first = JsonPath.read(json, "$.data.attachments[0].id");
        String url = "/api/payments/" + id + "/attachments";
        remove(first, "x").andExpect(jsonPath("$.code").value("PROOF_REQUIRED"));
        addFile(url).andExpect(jsonPath("$.data.attachments.length()").value(2));
        remove(first, "").andExpect(jsonPath("$.code").value("REASON_REQUIRED"));
        remove(first, "blurry").andExpect(status().isNoContent());
        json = mvc.perform(get(url).with(signedIn)).andExpect(jsonPath("$.data.length()").value(2))
                .andReturn().getResponse().getContentAsString();
        int second = JsonPath.read(json, "$.data[1].id");
        addFile(url + "?replaces=" + second + "&reason=wrong").andExpect(jsonPath("$.data.attachments.length()").value(1));
        // Removed files remain downloadable for the history, but leave the gallery.
        mvc.perform(get("/api/attachments/" + first).with(signedIn)).andExpect(status().isOk());
        mvc.perform(get("/api/attachments?clientId=" + clientId).with(signedIn))
                .andExpect(jsonPath("$.meta.totalElements").value(1));
        mvc.perform(get("/api/payments/" + id + "/audit").with(signedIn))
                .andExpect(jsonPath("$.data.length()").value(4));
    }

    private ResultActions addFile(String url) throws Exception {
        return mvc.perform(multipart(url).file(new MockMultipartFile("files", "n.pdf", "application/pdf", PDF))
                .header(CsrfHeaderFilter.HEADER, CsrfHeaderFilter.VALUE).with(signedIn));
    }

    private ResultActions remove(int fileId, String reason) throws Exception {
        return send(HttpMethod.DELETE, "/api/attachments/" + fileId + "?reason=" + reason, "");
    }
}
