package com.clienttrack.dashboard.service;

import com.clienttrack.activity.repository.ClientActivityLogRepository;
import com.clienttrack.client.repository.ClientRepository;
import com.clienttrack.dashboard.dto.Activity;
import com.clienttrack.dashboard.dto.Analytics;
import com.clienttrack.dashboard.dto.ClientTotal;
import com.clienttrack.dashboard.dto.Outstanding;
import com.clienttrack.dashboard.dto.RecentClient;
import com.clienttrack.dashboard.dto.Summary;
import com.clienttrack.payment.dto.PaymentResponse;
import com.clienttrack.payment.repository.PaymentRepository;
import com.clienttrack.payment.service.PaymentProgress;
import com.clienttrack.payment.service.PaymentStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Money totals and status counts cover every client, archived ones included.
 * The outstanding list leaves archived clients out, since it is for following up.
 */
@Service
@Transactional(readOnly = true)
public class DashboardService {

    private static final List<String> BUCKETS = List.of("0%", "1-25%", "26-50%", "51-75%", "76-99%", "100%");

    private final ClientRepository clients;
    private final PaymentRepository payments;
    private final ClientActivityLogRepository activity;

    public DashboardService(ClientRepository clients, PaymentRepository payments,
                            ClientActivityLogRepository activity) {
        this.clients = clients;
        this.payments = payments;
        this.activity = activity;
    }

    public Summary summary() {
        List<ClientTotal> all = clients.totals();
        Map<PaymentStatus, Long> byStatus = all.stream().collect(Collectors.groupingBy(
                c -> PaymentProgress.of(c.agreed(), c.received()).status(), Collectors.counting()));
        long archived = all.stream().filter(ClientTotal::archived).count();
        BigDecimal agreed = sum(all, ClientTotal::agreed);
        BigDecimal received = sum(all, ClientTotal::received);
        return new Summary(all.size(), all.size() - archived, archived,
                byStatus.getOrDefault(PaymentStatus.COMPLETED, 0L),
                byStatus.getOrDefault(PaymentStatus.PARTIALLY_PAID, 0L),
                byStatus.getOrDefault(PaymentStatus.NOT_STARTED, 0L),
                agreed, received, agreed.subtract(received));
    }

    public Analytics analytics() {
        YearMonth first = YearMonth.now().minusMonths(11);
        Map<YearMonth, BigDecimal> totals = payments.monthlyTotals(first.atDay(1)).stream()
                .collect(Collectors.toMap(m -> YearMonth.of(m.year(), m.month()), m -> m.total()));
        List<Analytics.Month> monthly = IntStream.range(0, 12).mapToObj(first::plusMonths)
                .map(m -> new Analytics.Month(m.toString(), totals.getOrDefault(m, BigDecimal.ZERO))).toList();
        Map<Integer, Long> counts = clients.totals().stream().collect(Collectors.groupingBy(
                c -> bucket(PaymentProgress.of(c.agreed(), c.received()).percentage()), Collectors.counting()));
        List<Analytics.Bucket> completion = IntStream.range(0, BUCKETS.size())
                .mapToObj(i -> new Analytics.Bucket(BUCKETS.get(i), counts.getOrDefault(i, 0L))).toList();
        return new Analytics(monthly, completion);
    }

    /** Index into BUCKETS. Anything above 0 and below 1 counts as started. */
    static int bucket(BigDecimal percentage) {
        double p = percentage.doubleValue();
        if (p == 0) return 0;
        if (p >= 100) return 5;
        if (p <= 25) return 1;
        if (p <= 50) return 2;
        return p <= 75 ? 3 : 4;
    }

    public List<Outstanding> outstanding() {
        return clients.totals().stream()
                .filter(c -> !c.archived() && c.remaining().signum() > 0)
                .sorted(Comparator.comparing(ClientTotal::remaining).reversed())
                .limit(5)
                .map(c -> new Outstanding(c.id(), c.clientCode(), c.fullName(), c.remaining()))
                .toList();
    }

    public List<RecentClient> recentClients() {
        return clients.findTop5ByOrderByCreatedAtDescIdDesc().stream()
                .map(c -> new RecentClient(c.getId(), c.getClientCode(), c.getFullName(), c.getAgreedAmount(),
                        c.getCreatedAt()))
                .toList();
    }

    public List<PaymentResponse> recentPayments() {
        return payments.findTop5ByOrderByCreatedAtDescIdDesc().stream()
                .map(p -> PaymentResponse.from(p, List.of())).toList();
    }

    public List<Activity> activity() {
        return activity.findTop15ByOrderByCreatedAtDescIdDesc().stream()
                .map(a -> new Activity(a.getId(), a.getActivityType(), a.getDescription(), a.getClient().getId(),
                        a.getClient().getFullName(), a.getCreatedAt()))
                .toList();
    }

    private static BigDecimal sum(List<ClientTotal> list, Function<ClientTotal, BigDecimal> value) {
        return list.stream().map(value).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
