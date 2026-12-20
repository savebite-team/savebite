package kg.savebite.api.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_batches")
public class InventoryBatch {
    @Id
    private UUID id;

    @Column(name = "location_id", nullable = false)
    private UUID locationId;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "quantity_received", nullable = false)
    private int quantityReceived;

    @Column(name = "quantity_on_hand", nullable = false)
    private int quantityOnHand;

    @Column(name = "unit_cost_minor", nullable = false)
    private long unitCostMinor;

    @Column(name = "sell_by", nullable = false)
    private Instant sellBy;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    protected InventoryBatch() {}

    public InventoryBatch(UUID id, UUID locationId, UUID productId, int quantity, long unitCostMinor,
                          Instant sellBy, Instant receivedAt) {
        this.id = id;
        this.locationId = locationId;
        this.productId = productId;
        this.quantityReceived = quantity;
        this.quantityOnHand = quantity;
        this.unitCostMinor = unitCostMinor;
        this.sellBy = sellBy;
        this.receivedAt = receivedAt;
    }

    /** Списывает до {@code wanted} единиц, возвращает фактически списанное количество. */
    int take(int wanted) {
        int taken = Math.min(wanted, quantityOnHand);
        quantityOnHand -= taken;
        return taken;
    }

    public UUID getId() { return id; }
    public UUID getLocationId() { return locationId; }
    public UUID getProductId() { return productId; }
    public int getQuantityReceived() { return quantityReceived; }
    public int getQuantityOnHand() { return quantityOnHand; }
    public long getUnitCostMinor() { return unitCostMinor; }
    public Instant getSellBy() { return sellBy; }
    public Instant getReceivedAt() { return receivedAt; }
}
