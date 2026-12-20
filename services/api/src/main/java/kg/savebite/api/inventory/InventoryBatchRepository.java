package kg.savebite.api.inventory;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface InventoryBatchRepository extends JpaRepository<InventoryBatch, UUID> {

    /** FEFO: сначала партии с ближайшим сроком. Просроченные партии не продаются. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select b from InventoryBatch b
            where b.locationId = :locationId and b.productId = :productId
              and b.quantityOnHand > 0 and b.sellBy > :now
            order by b.sellBy asc, b.id asc
            """)
    List<InventoryBatch> lockSellableFefo(UUID locationId, UUID productId, Instant now);
}
