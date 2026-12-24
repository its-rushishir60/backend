package com.clienttrack;

import com.clienttrack.auth.entity.Admin;
import com.clienttrack.auth.repository.AdminRepository;
import com.clienttrack.client.entity.Client;
import com.clienttrack.client.repository.ClientRepository;
import com.clienttrack.payment.entity.Payment;
import com.clienttrack.payment.entity.PaymentAuditLog;
import com.clienttrack.payment.entity.PaymentMethod;
import com.clienttrack.payment.entity.RecordStatus;
import com.clienttrack.payment.repository.PaymentAuditLogRepository;
import com.clienttrack.payment.repository.PaymentRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Needs a real MySQL (set DB_URL, DB_USERNAME, DB_PASSWORD). Changes are rolled back.
 * Run with: mvnw test -Dtest=PersistenceIT
 */
@SpringBootTest(properties = "app.jwt.secret=test-only-secret-0123456789-abcdefghij")
@Transactional
class PersistenceIT {

    @Autowired AdminRepository admins;
    @Autowired ClientRepository clients;
    @Autowired PaymentRepository payments;
    @Autowired PaymentAuditLogRepository audits;
    @Autowired EntityManager entityManager;

    @Test
    void savesAClientWithPaymentsAndAuditHistory() {
        Client client = new Client();
        client.setFullName("Test Client");
        client.setPhone("9000000000");
        client.setRegistrationDate(LocalDate.now());
        client.setAgreedAmount(new BigDecimal("50000.00"));
        clients.saveAndFlush(client);
        client.assignCode();

        assertThat(payments.sumValidAmount(client.getId())).isEqualByComparingTo("0");

        Payment counted = payments.save(payment(client, "10000.00"));
        Payment reversed = payment(client, "5000.00");
        reversed.setStatus(RecordStatus.REVERSED);
        payments.save(reversed);

        Admin admin = new Admin();
        admin.setName("Test Admin");
        admin.setEmail("test-" + UUID.randomUUID() + "@example.invalid");
        admin.setPassword("not-a-real-hash");
        admins.save(admin);
        audits.save(new PaymentAuditLog(counted, admin, "CREATED", null, null, "{\"amount\":\"10000.00\"}"));

        entityManager.flush();
        entityManager.clear();

        assertThat(clients.findByIdForUpdate(client.getId())).get()
                .extracting(Client::getClientCode).isEqualTo("CL-%06d".formatted(client.getId()));
        assertThat(payments.sumValidAmount(client.getId())).isEqualByComparingTo("10000.00");
        assertThat(audits.findByPaymentIdOrderByCreatedAtDesc(counted.getId())).singleElement()
                // MySQL reformats JSON, and it must come back as an object, not a quoted string.
                .satisfies(log -> assertThat(log.getUpdatedValues()).startsWith("{").contains("10000.00"));
    }

    private static Payment payment(Client client, String amount) {
        Payment payment = new Payment();
        payment.setClient(client);
        payment.setAmount(new BigDecimal(amount));
        payment.setPaymentDate(LocalDate.now());
        payment.setPaymentMethod(PaymentMethod.UPI);
        payment.setIdempotencyKey(UUID.randomUUID().toString());
        return payment;
    }
}
