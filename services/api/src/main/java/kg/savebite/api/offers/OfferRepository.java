package kg.savebite.api.offers;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface OfferRepository extends JpaRepository<Offer, UUID> {

    List<Offer> findByLocationIdOrderByCreatedAtDesc(UUID locationId);

    /**
     * Атомарная бронь: условный UPDATE. Из двух покупателей последней единицы
     * ровно один получит 1 обновлённую строку, второй — 0 (→ 409).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE offers
               SET quantity_reserved = quantity_reserved + :qty,
                   status = CASE WHEN quantity_reserved + quantity_sold + :qty = quantity_total
                                 THEN 'SOLD_OUT' ELSE status END,
                   version = version + 1
             WHERE id = :offerId
               AND status = 'ACTIVE'
               AND pickup_end > :now
               AND quantity_reserved + quantity_sold + :qty <= quantity_total
            """, nativeQuery = true)
    int tryReserve(UUID offerId, int qty, Instant now);

    /** Освобождение брони при отмене или истечении. SOLD_OUT снова становится ACTIVE, если окно ещё открыто. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE offers
               SET quantity_reserved = quantity_reserved - :qty,
                   status = CASE WHEN status = 'SOLD_OUT' AND pickup_end > :now THEN 'ACTIVE' ELSE status END,
                   version = version + 1
             WHERE id = :offerId AND quantity_reserved >= :qty
            """, nativeQuery = true)
    int release(UUID offerId, int qty, Instant now);

    /** Перевод брони в продажу при выдаче. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE offers
               SET quantity_reserved = quantity_reserved - :qty,
                   quantity_sold = quantity_sold + :qty,
                   version = version + 1
             WHERE id = :offerId AND quantity_reserved >= :qty
            """, nativeQuery = true)
    int markSold(UUID offerId, int qty);

    @Transactional
    @Modifying
    @Query(value = """
            UPDATE offers SET status = 'EXPIRED', version = version + 1
             WHERE status IN ('SCHEDULED','ACTIVE','PAUSED','SOLD_OUT') AND pickup_end <= :now
            """, nativeQuery = true)
    int expireFinished(Instant now);
}
