package kg.savebite.api.offers;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import kg.savebite.api.shared.ApiException;

@Entity
@Table(name = "offers")
public class Offer {
    @Id
    private UUID id;

    @Column(name = "location_id", nullable = false)
    private UUID locationId;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OfferType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OfferStatus status;

    @Column(name = "base_price_minor", nullable = false)
    private long basePriceMinor;

    @Column(name = "price_minor", nullable = false)
    private long priceMinor;

    @Column(name = "quantity_total", nullable = false)
    private int quantityTotal;

    @Column(name = "quantity_reserved", nullable = false)
    private int quantityReserved;

    @Column(name = "quantity_sold", nullable = false)
    private int quantitySold;

    @Column(name = "pickup_start", nullable = false)
    private Instant pickupStart;

    @Column(name = "pickup_end", nullable = false)
    private Instant pickupEnd;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    private long version;

    protected Offer() {}

    public Offer(UUID id, UUID locationId, UUID productId, long basePriceMinor, long priceMinor, int quantityTotal,
                 Instant pickupStart, Instant pickupEnd, UUID createdBy, Instant createdAt) {
        this.id = id;
        this.locationId = locationId;
        this.productId = productId;
        this.type = OfferType.DISCOUNTED_PRODUCT;
        this.status = OfferStatus.ACTIVE;
        this.basePriceMinor = basePriceMinor;
        this.priceMinor = priceMinor;
        this.quantityTotal = quantityTotal;
        this.pickupStart = pickupStart;
        this.pickupEnd = pickupEnd;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public void pause() {
        if (status != OfferStatus.ACTIVE && status != OfferStatus.SOLD_OUT) {
            throw ApiException.conflict("OFFER_NOT_PAUSABLE", "Offer cannot be paused in status " + status);
        }
        status = OfferStatus.PAUSED;
    }

    public int quantityAvailable() {
        return quantityTotal - quantityReserved - quantitySold;
    }

    public UUID getId() { return id; }
    public UUID getLocationId() { return locationId; }
    public UUID getProductId() { return productId; }
    public OfferType getType() { return type; }
    public OfferStatus getStatus() { return status; }
    public long getBasePriceMinor() { return basePriceMinor; }
    public long getPriceMinor() { return priceMinor; }
    public int getQuantityTotal() { return quantityTotal; }
    public int getQuantityReserved() { return quantityReserved; }
    public int getQuantitySold() { return quantitySold; }
    public Instant getPickupStart() { return pickupStart; }
    public Instant getPickupEnd() { return pickupEnd; }
}
