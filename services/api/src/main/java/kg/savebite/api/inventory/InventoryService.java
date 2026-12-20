package kg.savebite.api.inventory;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import kg.savebite.api.catalog.CatalogService;
import kg.savebite.api.inventory.InventoryDtos.BatchDto;
import kg.savebite.api.inventory.InventoryDtos.Consumption;
import kg.savebite.api.inventory.InventoryDtos.ReceiveBatchRequest;
import kg.savebite.api.inventory.InventoryDtos.StockItem;
import kg.savebite.api.organization.AccessGuard;
import kg.savebite.api.organization.Location;
import kg.savebite.api.shared.ApiException;
import kg.savebite.api.shared.CurrentUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Учёт остатков.
 * onHand    — физически есть, по непросроченным партиям;
 * allocated — выделено в активные предложения (total - sold);
 * reserved  — забронировано покупателями, но ещё не выдано;
 * available — можно выделить в новое предложение = onHand - allocated.
 */
@Service
public class InventoryService {
    private static final String ACTIVE_OFFER_STATUSES = "('ACTIVE','PAUSED','SOLD_OUT')";

    private final InventoryBatchRepository batches;
    private final CatalogService catalog;
    private final AccessGuard guard;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public InventoryService(InventoryBatchRepository batches, CatalogService catalog, AccessGuard guard,
                            JdbcTemplate jdbc, Clock clock) {
        this.batches = batches;
        this.catalog = catalog;
        this.guard = guard;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional
    public BatchDto receive(CurrentUser user, UUID locationId, ReceiveBatchRequest req) {
        Location location = guard.requireLocation(locationId, user.id(), AccessGuard.OPERATE);
        catalog.requireProductInOrg(req.productId(), location.getOrganizationId());
        Instant now = clock.instant();
        if (!req.sellBy().isAfter(now)) {
            throw ApiException.unprocessable("SELL_BY_IN_PAST", "Sell-by must be in the future");
        }
        InventoryBatch batch = batches.save(new InventoryBatch(UUID.randomUUID(), locationId, req.productId(),
                req.quantity(), req.unitCostMinor(), req.sellBy(), now));
        insertMovement(batch.getId(), "RECEIPT", req.quantity(), null, user.id(), now);
        return BatchDto.from(batch);
    }

    @Transactional(readOnly = true)
    public List<StockItem> stock(CurrentUser user, UUID locationId) {
        Location location = guard.requireLocation(locationId, user.id(), AccessGuard.OPERATE);
        Timestamp now = Timestamp.from(clock.instant());
        return jdbc.query("""
                SELECT p.id, p.name,
                  COALESCE((SELECT SUM(b.quantity_on_hand) FROM inventory_batches b
                            WHERE b.location_id = ? AND b.product_id = p.id AND b.sell_by > ?), 0) AS on_hand,
                  COALESCE((SELECT SUM(o.quantity_total - o.quantity_sold) FROM offers o
                            WHERE o.location_id = ? AND o.product_id = p.id AND o.status IN %s), 0) AS allocated,
                  COALESCE((SELECT SUM(o.quantity_reserved) FROM offers o
                            WHERE o.location_id = ? AND o.product_id = p.id AND o.status IN %s), 0) AS reserved,
                  (SELECT MIN(b.sell_by) FROM inventory_batches b
                   WHERE b.location_id = ? AND b.product_id = p.id AND b.quantity_on_hand > 0 AND b.sell_by > ?) AS nearest
                FROM products p
                WHERE p.organization_id = ? AND p.archived = false
                  AND EXISTS (SELECT 1 FROM inventory_batches b WHERE b.location_id = ? AND b.product_id = p.id)
                ORDER BY p.name
                """.formatted(ACTIVE_OFFER_STATUSES, ACTIVE_OFFER_STATUSES),
                (rs, i) -> {
                    int onHand = rs.getInt("on_hand");
                    int allocated = rs.getInt("allocated");
                    Timestamp nearest = rs.getTimestamp("nearest");
                    return new StockItem(rs.getObject("id", UUID.class), rs.getString("name"), onHand, allocated,
                            rs.getInt("reserved"), Math.max(0, onHand - allocated),
                            nearest == null ? null : nearest.toInstant());
                },
                locationId, now, locationId, locationId, locationId, now, location.getOrganizationId(), locationId);
    }

    /**
     * Сколько единиц ещё можно выделить в новое предложение.
     * Вызывать внутри транзакции, где филиал уже заблокирован (LocationRepository.lockById).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public int availableForAllocation(UUID locationId, UUID productId) {
        Timestamp now = Timestamp.from(clock.instant());
        Integer value = jdbc.queryForObject("""
                SELECT COALESCE((SELECT SUM(quantity_on_hand) FROM inventory_batches
                                 WHERE location_id = ? AND product_id = ? AND sell_by > ?), 0)
                     - COALESCE((SELECT SUM(quantity_total - quantity_sold) FROM offers
                                 WHERE location_id = ? AND product_id = ? AND status IN %s), 0)
                """.formatted(ACTIVE_OFFER_STATUSES), Integer.class,
                locationId, productId, now, locationId, productId);
        return value == null ? 0 : value;
    }

    /** Физическое списание при выдаче заказа, FEFO. Вызывается один раз на заказ. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Consumption consumeForPickup(UUID locationId, UUID productId, int quantity, UUID orderId, UUID actorId) {
        Instant now = clock.instant();
        List<InventoryBatch> sellable = batches.lockSellableFefo(locationId, productId, now);
        int remaining = quantity;
        long cost = 0;
        for (InventoryBatch batch : sellable) {
            if (remaining == 0) {
                break;
            }
            int taken = batch.take(remaining);
            if (taken > 0) {
                remaining -= taken;
                cost += taken * batch.getUnitCostMinor();
                insertMovement(batch.getId(), "PICKUP", -taken, orderId, actorId, now);
            }
        }
        if (remaining > 0) {
            // Транзакция откатится целиком: ни одна партия не будет списана частично.
            throw ApiException.conflict("INSUFFICIENT_STOCK", "Not enough sellable stock to fulfill order");
        }
        return new Consumption(quantity, cost);
    }

    private void insertMovement(UUID batchId, String type, int quantity, UUID referenceId, UUID actorId, Instant at) {
        jdbc.update("""
                INSERT INTO stock_movements (id, batch_id, type, quantity, reference_id, actor_id, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), batchId, type, quantity, referenceId, actorId, Timestamp.from(at));
    }
}
