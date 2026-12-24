package com.clienttrack.report.service;

import com.clienttrack.client.repository.ClientRepository;
import com.clienttrack.common.exception.BusinessRuleException;
import com.clienttrack.common.exception.ResourceNotFoundException;
import com.clienttrack.dashboard.dto.ClientTotal;
import com.clienttrack.dashboard.dto.Summary;
import com.clienttrack.dashboard.service.DashboardService;
import com.clienttrack.payment.entity.Payment;
import com.clienttrack.payment.entity.RecordStatus;
import com.clienttrack.payment.repository.PaymentRepository;
import com.clienttrack.payment.service.PaymentProgress;
import com.clienttrack.report.dto.Report;
import com.clienttrack.report.dto.Report.Figure;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ReportService {

    // Stand-ins for "no limit" that MySQL can store.
    private static final LocalDate EARLIEST = LocalDate.of(1900, 1, 1);
    private static final LocalDate LATEST = LocalDate.of(9999, 12, 31);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final ClientRepository clients;
    private final PaymentRepository payments;
    private final DashboardService dashboard;

    public ReportService(ClientRepository clients, PaymentRepository payments, DashboardService dashboard) {
        this.clients = clients;
        this.payments = payments;
        this.dashboard = dashboard;
    }

    /** Client-wise summary. Totals are to date; "in period" follows the date filter. */
    public Report clients(LocalDate from, LocalDate to) {
        Map<Long, BigDecimal> inPeriod = valid(load(from, to, null)).stream().collect(Collectors.groupingBy(
                p -> p.getClient().getId(), Collectors.reducing(BigDecimal.ZERO, Payment::getAmount, BigDecimal::add)));
        List<List<Object>> rows = clients.totals().stream()
                .sorted(Comparator.comparing(ClientTotal::fullName, String.CASE_INSENSITIVE_ORDER))
                .map(c -> List.<Object>of(c.clientCode(), c.fullName(),
                        PaymentProgress.of(c.agreed(), c.received()).status().name().replace('_', ' '),
                        c.archived() ? "Archived" : "Active", c.agreed(), c.received(),
                        inPeriod.getOrDefault(c.id(), BigDecimal.ZERO), c.remaining()))
                .toList();
        return new Report("Client payment summary", period(from, to), List.of(new Figure("Clients", (long) rows.size())),
                List.of("Client ID", "Name", "Payment status", "State", "Agreed", "Received", "Received in period",
                        "Remaining"), rows);
    }

    /** Payment records; with a client id this is that client's payment history. */
    public Report payments(LocalDate from, LocalDate to, Long clientId) {
        String title = "Payment records";
        if (clientId != null) {
            var client = clients.findById(clientId)
                    .orElseThrow(() -> new ResourceNotFoundException("Client", clientId));
            title = "Payment history: " + client.getFullName() + " (" + client.getClientCode() + ")";
        }
        List<Payment> found = load(from, to, clientId);
        List<List<Object>> rows = found.stream().map(p -> List.<Object>of(
                p.getPaymentCode(), p.getPaymentDate().format(DATE), p.getClient().getFullName(),
                p.getPaymentMethod().name().replace('_', ' '),
                p.getTransactionReference() == null ? "" : p.getTransactionReference(),
                p.getStatus().name(), p.getAmount())).toList();
        List<Payment> counted = valid(found);
        return new Report(title, period(from, to), List.of(
                new Figure("Valid entries", (long) counted.size()), new Figure("Total received", total(counted))),
                List.of("Payment ID", "Date", "Client", "Method", "Reference", "Record", "Amount"), rows);
    }

    /** Headline figures (as of now) with month-by-month collection for the period. */
    public Report summary(LocalDate from, LocalDate to) {
        Summary s = dashboard.summary();
        List<Payment> counted = valid(load(from, to, null));
        Map<YearMonth, List<Payment>> months = counted.stream().collect(Collectors.groupingBy(
                p -> YearMonth.from(p.getPaymentDate()), TreeMap::new, Collectors.toList()));
        List<List<Object>> rows = months.entrySet().stream()
                .map(e -> List.<Object>of(e.getKey().toString(), (long) e.getValue().size(), total(e.getValue())))
                .toList();
        return new Report("Payment summary", period(from, to), List.of(
                new Figure("Total clients", s.totalClients()),
                new Figure("Completed clients", s.completed()),
                new Figure("Partially paid clients", s.partiallyPaid()),
                new Figure("Not started clients", s.notStarted()),
                new Figure("Total agreed", s.totalAgreed()),
                new Figure("Total received", s.totalReceived()),
                new Figure("Total remaining", s.totalRemaining()),
                new Figure("Received in period", total(counted))),
                List.of("Month", "Entries", "Amount"), rows);
    }

    private List<Payment> load(LocalDate from, LocalDate to, Long clientId) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessRuleException("BAD_PERIOD", "The start date is after the end date");
        }
        return payments.forReport(from == null ? EARLIEST : from, to == null ? LATEST : to, clientId);
    }

    private static List<Payment> valid(List<Payment> list) {
        return list.stream().filter(p -> p.getStatus() == RecordStatus.VALID).toList();
    }

    private static BigDecimal total(List<Payment> list) {
        return list.stream().map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String period(LocalDate from, LocalDate to) {
        if (from == null && to == null) return "All dates";
        return (from == null ? "Start" : from.format(DATE)) + " to " + (to == null ? "today" : to.format(DATE));
    }
}
