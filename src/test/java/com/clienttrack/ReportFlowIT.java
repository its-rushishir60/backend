package com.clienttrack;

import com.clienttrack.client.entity.Client;
import com.clienttrack.client.repository.ClientRepository;
import com.clienttrack.payment.entity.Payment;
import com.clienttrack.payment.entity.PaymentMethod;
import com.clienttrack.payment.entity.RecordStatus;
import com.clienttrack.payment.repository.PaymentRepository;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest(properties = "app.jwt.secret=test-only-secret-0123456789-abcdefghij")
@AutoConfigureMockMvc
@Transactional
@WithMockUser(roles = "ADMIN")
class ReportFlowIT {

    @Autowired MockMvc mvc;
    @Autowired ClientRepository clients;
    @Autowired PaymentRepository payments;

    @Test
    void filtersByDateAndExportsTheSameFigures() throws Exception {
        Client client = new Client();
        client.setFullName("=Report Test");
        client.setPhone("9000000000");
        client.setRegistrationDate(LocalDate.now());
        client.setAgreedAmount(new BigDecimal("5000.00"));
        clients.saveAndFlush(client);
        client.assignCode();
        save(client, "1234.50", LocalDate.of(2025, 3, 10), RecordStatus.VALID);
        save(client, "999.00", LocalDate.of(2025, 3, 11), RecordStatus.REVERSED);
        save(client, "100.00", LocalDate.of(2025, 5, 1), RecordStatus.VALID);

        String url = "/api/reports/payments?clientId=" + client.getId() + "&from=2025-03-01&to=2025-03-31";
        mvc.perform(get(url))
                .andExpect(jsonPath("$.data.rows.length()").value(2))
                .andExpect(jsonPath("$.data.summary[1].value").value(1234.5));
        mvc.perform(get("/api/reports/payments?from=2025-04-01&to=2025-03-01"))
                .andExpect(jsonPath("$.code").value("BAD_PERIOD"));

        byte[] xlsx = mvc.perform(get(url + "&format=xlsx")).andReturn().getResponse().getContentAsByteArray();
        try (var book = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            var sheet = book.getSheetAt(0);
            assertThat(sheet.getRow(3).getCell(1).getNumericCellValue()).isEqualTo(1234.5);
            // A name starting with "=" stays text and is not run as a formula.
            assertThat(sheet.getRow(6).getCell(2).getStringCellValue()).isEqualTo("=Report Test");
        }
        byte[] pdf = mvc.perform(get(url + "&format=pdf")).andReturn().getResponse().getContentAsByteArray();
        try (var reader = new PdfReader(pdf)) {
            assertThat(new PdfTextExtractor(reader).getTextFromPage(1)).contains("1,234.50", "Report Test");
        }
        for (String name : new String[]{"clients", "payment-summary"}) {
            for (String format : new String[]{"json", "pdf", "xlsx"}) {
                assertThat(mvc.perform(get("/api/reports/" + name + "?format=" + format))
                        .andReturn().getResponse().getStatus()).isEqualTo(200);
            }
        }
    }

    private void save(Client client, String amount, LocalDate date, RecordStatus status) {
        Payment p = new Payment();
        p.setClient(client);
        p.setAmount(new BigDecimal(amount));
        p.setPaymentDate(date);
        p.setPaymentMethod(PaymentMethod.CASH);
        p.setStatus(status);
        p.setIdempotencyKey(UUID.randomUUID().toString());
        payments.saveAndFlush(p);
        p.assignCode();
        payments.flush();
    }
}
