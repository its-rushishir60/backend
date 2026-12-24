package com.clienttrack.payment.repository;

import com.clienttrack.dashboard.dto.MonthTotal;
import com.clienttrack.payment.entity.Payment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long>, JpaSpecificationExecutor<Payment> {

    @EntityGraph(attributePaths = "client")
    List<Payment> findTop5ByOrderByCreatedAtDescIdDesc();

    @Query("""
            select new com.clienttrack.dashboard.dto.MonthTotal(year(p.paymentDate), month(p.paymentDate), sum(p.amount))
            from Payment p
            where p.status = com.clienttrack.payment.entity.RecordStatus.VALID and p.paymentDate >= :from
            group by year(p.paymentDate), month(p.paymentDate)
            """)
    List<MonthTotal> monthlyTotals(@Param("from") java.time.LocalDate from);

    /** For reports: every record in the period, reversed ones included. */
    @Query("""
            select p from Payment p join fetch p.client c
            where p.paymentDate between :from and :to and (:clientId is null or c.id = :clientId)
            order by p.paymentDate, p.id
            """)
    List<Payment> forReport(@Param("from") java.time.LocalDate from, @Param("to") java.time.LocalDate to,
                            @Param("clientId") Long clientId);

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    record EntryStats(long count, java.time.LocalDate lastDate) {
    }

    @Query("""
            select new com.clienttrack.payment.repository.PaymentRepository$EntryStats(count(p), max(p.paymentDate))
            from Payment p
            where p.client.id = :clientId and p.status = com.clienttrack.payment.entity.RecordStatus.VALID
            """)
    EntryStats entryStats(@Param("clientId") Long clientId);

    /** Total of the payments that count; zero when there are none. */
    @Query("""
            select coalesce(sum(p.amount), 0) from Payment p
            where p.client.id = :clientId and p.status = com.clienttrack.payment.entity.RecordStatus.VALID
            """)
    BigDecimal sumValidAmount(@Param("clientId") Long clientId);
}
