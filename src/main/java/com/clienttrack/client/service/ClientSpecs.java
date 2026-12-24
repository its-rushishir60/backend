package com.clienttrack.client.service;

import com.clienttrack.client.entity.Client;
import com.clienttrack.payment.entity.Payment;
import com.clienttrack.payment.entity.RecordStatus;
import com.clienttrack.payment.service.PaymentStatus;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

final class ClientSpecs {

    private ClientSpecs() {
    }

    static Specification<Client> matching(String q, PaymentStatus status, boolean archived,
                                          LocalDate from, LocalDate to) {
        return (client, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            where.add(cb.equal(client.get("archived"), archived));
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                where.add(cb.or(Stream.of("clientCode", "fullName", "email", "phone", "companyName")
                        .map(field -> cb.like(cb.lower(client.get(field)), like, '\\'))
                        .toArray(Predicate[]::new)));
            }
            if (from != null) where.add(cb.greaterThanOrEqualTo(client.get("registrationDate"), from));
            if (to != null) where.add(cb.lessThanOrEqualTo(client.get("registrationDate"), to));
            if (status != null) {
                Subquery<BigDecimal> sum = query.subquery(BigDecimal.class);
                Root<Payment> payment = sum.from(Payment.class);
                sum.select(cb.sum(payment.<BigDecimal>get("amount")))
                        .where(cb.equal(payment.get("client"), client),
                                cb.equal(payment.get("status"), RecordStatus.VALID));
                Expression<BigDecimal> received = cb.coalesce(sum, BigDecimal.ZERO);
                Expression<BigDecimal> agreed = client.get("agreedAmount");
                where.add(switch (status) {
                    case NOT_STARTED -> cb.equal(received, BigDecimal.ZERO);
                    case PARTIALLY_PAID -> cb.and(cb.greaterThan(received, BigDecimal.ZERO),
                            cb.lessThan(received, agreed));
                    case COMPLETED -> cb.and(cb.greaterThan(received, BigDecimal.ZERO),
                            cb.greaterThanOrEqualTo(received, agreed));
                });
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
    }
}
