package com.clienttrack.client.repository;

import com.clienttrack.client.entity.Client;
import com.clienttrack.dashboard.dto.ClientTotal;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ClientRepository extends JpaRepository<Client, Long>, JpaSpecificationExecutor<Client> {

    /** Every client with the total that counts towards it. */
    @Query("""
            select new com.clienttrack.dashboard.dto.ClientTotal(c.id, c.clientCode, c.fullName, c.agreedAmount,
                c.archived, coalesce(sum(p.amount), 0))
            from Client c left join Payment p
                on p.client = c and p.status = com.clienttrack.payment.entity.RecordStatus.VALID
            group by c.id, c.clientCode, c.fullName, c.agreedAmount, c.archived
            """)
    List<ClientTotal> totals();

    List<Client> findTop5ByOrderByCreatedAtDescIdDesc();

    /** Row lock that serialises payment changes for one client. Use inside a transaction. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Client c where c.id = :id")
    Optional<Client> findByIdForUpdate(@Param("id") Long id);
}
