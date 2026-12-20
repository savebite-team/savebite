package kg.savebite.api.orders;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface OrderRepository extends JpaRepository<CustomerOrder, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.id = :id")
    Optional<CustomerOrder> lockById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.locationId = :locationId and o.pickupCodeHash = :hash")
    Optional<CustomerOrder> lockByPickupCode(UUID locationId, String hash);

    List<CustomerOrder> findByCustomerIdOrderByCreatedAtDesc(UUID customerId, Pageable pageable);

    List<CustomerOrder> findByLocationIdOrderByCreatedAtDesc(UUID locationId, Pageable pageable);

    @Query("""
            select o.id from CustomerOrder o
            where o.status in (kg.savebite.api.orders.OrderStatus.RESERVED,
                               kg.savebite.api.orders.OrderStatus.CONFIRMED,
                               kg.savebite.api.orders.OrderStatus.READY)
              and o.expiresAt <= :now
            order by o.expiresAt
            """)
    List<UUID> findExpiredActiveIds(Instant now, Pageable pageable);
}
