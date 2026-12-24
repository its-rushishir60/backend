package com.clienttrack;

import com.clienttrack.client.entity.Client;
import com.clienttrack.client.repository.ClientRepository;
import com.clienttrack.dashboard.dto.Summary;
import com.clienttrack.dashboard.service.DashboardService;
import com.clienttrack.payment.entity.Payment;
import com.clienttrack.payment.entity.PaymentMethod;
import com.clienttrack.payment.entity.RecordStatus;
import com.clienttrack.payment.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Compares before and after, so existing rows do not matter. */
@SpringBootTest(properties = "app.jwt.secret=test-only-secret-0123456789-abcdefghij")
@Transactional
class DashboardFlowIT {

    @Autowired DashboardService dashboard;
    @Autowired ClientRepository clients;
    @Autowired PaymentRepository payments;

    @Test
    void totalsCountOnlyValidPayments() {
        Summary before = dashboard.summary();
        BigDecimal thisMonth = dashboard.analytics().monthly().getLast().total();

        Client client = new Client();
        client.setFullName("Dash Test");
        client.setPhone("9000000000");
        client.setRegistrationDate(LocalDate.now());
        client.setAgreedAmount(new BigDecimal("1000.00"));
        client.setArchived(true);
        clients.saveAndFlush(client);
        save(client, "250.00", RecordStatus.VALID);
        save(client, "500.00", RecordStatus.REVERSED);

        Summary after = dashboard.summary();
        assertThat(after.totalClients() - before.totalClients()).isEqualTo(1);
        assertThat(after.archivedClients() - before.archivedClients()).isEqualTo(1);
        assertThat(after.partiallyPaid() - before.partiallyPaid()).isEqualTo(1);
        assertThat(after.totalReceived().subtract(before.totalReceived())).isEqualByComparingTo("250");
        assertThat(after.totalRemaining().subtract(before.totalRemaining())).isEqualByComparingTo("750");
        assertThat(dashboard.analytics().monthly()).hasSize(12);
        assertThat(dashboard.analytics().monthly().getLast().total().subtract(thisMonth)).isEqualByComparingTo("250");
        assertThat(dashboard.outstanding()).noneMatch(o -> o.id().equals(client.getId()));
        assertThat(dashboard.recentPayments()).isNotEmpty();
    }

    private void save(Client client, String amount, RecordStatus status) {
        Payment p = new Payment();
        p.setClient(client);
        p.setAmount(new BigDecimal(amount));
        p.setPaymentDate(LocalDate.now());
        p.setPaymentMethod(PaymentMethod.CASH);
        p.setStatus(status);
        p.setIdempotencyKey(UUID.randomUUID().toString());
        payments.saveAndFlush(p);
    }
}
