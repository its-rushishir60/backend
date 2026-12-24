package com.clienttrack;

import com.clienttrack.client.repository.ClientRepository;
import com.clienttrack.payment.entity.Payment;
import com.clienttrack.payment.entity.PaymentMethod;
import com.clienttrack.payment.repository.PaymentRepository;
import com.clienttrack.security.CsrfHeaderFilter;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"app.jwt.secret=test-only-secret-0123456789-abcdefghij",
        "app.storage.root=target/test-uploads"})
@AutoConfigureMockMvc
@Transactional
@WithMockUser(roles = "ADMIN")
class ClientFlowIT {

    @Autowired MockMvc mvc;
    @Autowired ClientRepository clients;
    @Autowired PaymentRepository payments;

    private final String tag = "T" + UUID.randomUUID().toString().substring(0, 8);

    private ResultActions send(HttpMethod method, String url, String body) throws Exception {
        return mvc.perform(request(method, url).header(CsrfHeaderFilter.HEADER, CsrfHeaderFilter.VALUE)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String body(String agreed, Long version) {
        return """
                {"fullName":"%s","phone":"9000000000","email":"","registrationDate":"2026-01-15",
                 "agreedAmount":%s,"version":%s}""".formatted(tag, agreed, version);
    }

    private long create() throws Exception {
        String json = send(HttpMethod.POST, "/api/clients", body("1000", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("NOT_STARTED"))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.data.id")).longValue();
    }

    private void pay(long clientId, String amount) {
        Payment p = new Payment();
        p.setClient(clients.findById(clientId).orElseThrow());
        p.setAmount(new BigDecimal(amount));
        p.setPaymentDate(LocalDate.now());
        p.setPaymentMethod(PaymentMethod.CASH);
        p.setIdempotencyKey(UUID.randomUUID().toString());
        payments.saveAndFlush(p);
    }

    private void expectCount(String query, int count) throws Exception {
        mvc.perform(get("/api/clients?q=" + tag + query)).andExpect(jsonPath("$.meta.totalElements").value(count));
    }

    @Test
    void searchFiltersAndArchive() throws Exception {
        long id = create();
        expectCount("", 1);
        expectCount("&status=NOT_STARTED", 1);
        pay(id, "400");
        expectCount("&status=PARTIALLY_PAID", 1);
        expectCount("&status=COMPLETED", 0);
        pay(id, "600");
        expectCount("&status=COMPLETED", 1);
        expectCount("&from=2026-02-01", 0);
        send(HttpMethod.PATCH, "/api/clients/" + id + "/archive", "").andExpect(status().isOk());
        expectCount("", 0);
        expectCount("&archived=true", 1);
    }

    @Test
    void updateRules() throws Exception {
        long created = create();
        long v = clients.findById(created).orElseThrow().getVersion();
        long id = created;
        pay(id, "400");
        send(HttpMethod.PUT, "/api/clients/" + id, body("300", v)).andExpect(status().isUnprocessableContent());
        send(HttpMethod.PUT, "/api/clients/" + id, body("2000", v + 9)).andExpect(status().isConflict());
        send(HttpMethod.PUT, "/api/clients/" + id, body("2000", v))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.remaining").value(1600.0));
        send(HttpMethod.POST, "/api/clients", "{}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.fullName").exists());
    }

    @Test
    void profileImageIsCheckedByContent() throws Exception {
        String url = "/api/clients/" + create() + "/profile-image";
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0};
        for (var test : new Object[][]{{"<script>".getBytes(), 422}, {png, 200}}) {
            mvc.perform(multipart(HttpMethod.PUT, url)
                            .file(new MockMultipartFile("file", "a.png", "image/png", (byte[]) test[0]))
                            .header(CsrfHeaderFilter.HEADER, CsrfHeaderFilter.VALUE))
                    .andExpect(status().is((int) test[1]));
        }
        mvc.perform(get(url)).andExpect(content().contentType("image/png")).andExpect(content().bytes(png));
    }

    @Test
    void summaryNotesAndTimeline() throws Exception {
        long id = create();
        String base = "/api/clients/" + id;
        pay(id, "250");
        mvc.perform(get(base + "/summary"))
                .andExpect(jsonPath("$.data.entryCount").value(1))
                .andExpect(jsonPath("$.data.lastPaymentDate").value(LocalDate.now().toString()))
                .andExpect(jsonPath("$.data.percentage").value(25.0));
        send(HttpMethod.POST, base + "/notes", "{\"note\":\" \"}").andExpect(status().isBadRequest());
        String json = send(HttpMethod.POST, base + "/notes", "{\"note\":\"first\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String note = base + "/notes/" + JsonPath.read(json, "$.data.id");
        send(HttpMethod.PUT, note, "{\"note\":\"second\"}").andExpect(jsonPath("$.data.note").value("second"));
        // A note is only reachable through the client that owns it.
        send(HttpMethod.DELETE, note.replace(base, "/api/clients/" + create()), "").andExpect(status().isNotFound());
        send(HttpMethod.DELETE, note, "").andExpect(status().isNoContent());
        mvc.perform(get(base + "/notes")).andExpect(jsonPath("$.data.length()").value(0));
        mvc.perform(get(base + "/activity")).andExpect(jsonPath("$.meta.totalElements").value(4));
    }
}
