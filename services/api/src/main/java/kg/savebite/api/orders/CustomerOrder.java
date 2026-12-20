package kg.savebite.api.orders;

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
@Table(name = "orders")
public class CustomerOrder {
    @Id
    private UUID id;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "offer_id", nullable = false)
    private UUID offerId;

    @Column(name = "location_id", nullable = false)
    private UUID locationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @Column(nullable = false)
    private int quantity;

    /** Снимок цены на момент брони. Дальнейшие изменения цены предложения на заказ не влияют. */
    @Column(name = "unit_price_minor", nullable = false)
    private long unitPriceMinor;

    @Column(name = "payment_method", nullable = false)
    private String paymentMethod;

    @Column(name = "pickup_code_hash", nullable = false)
    private String pickupCodeHash;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "picked_up_at")
    private Instant pickedUpAt;

    @Column(name = "picked_up_by")
    private UUID pickedUpBy;

    @Version
    private long version;

    protected CustomerOrder() {}

    public CustomerOrder(UUID id, UUID customerId, UUID offerId, UUID locationId, int quantity, long unitPriceMinor,
                         String pickupCodeHash, Instant createdAt, Instant expiresAt) {
        this.id = id;
        this.customerId = customerId;
        this.offerId = offerId;
        this.locationId = locationId;
        this.status = OrderStatus.RESERVED;
        this.quantity = quantity;
        this.unitPriceMinor = unitPriceMinor;
        this.paymentMethod = "PAY_AT_PICKUP";
        this.pickupCodeHash = pickupCodeHash;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public void transitionTo(OrderStatus target) {
        if (!status.canTransitionTo(target)) {
            throw ApiException.conflict("INVALID_ORDER_TRANSITION",
                    "Order cannot move from " + status + " to " + target);
        }
        status = target;
    }

    public void markPickedUp(Instant at, UUID staffId) {
        transitionTo(OrderStatus.PICKED_UP);
        pickedUpAt = at;
        pickedUpBy = staffId;
    }

    public long totalPriceMinor() {
        return unitPriceMinor * quantity;
    }

    public UUID getId() { return id; }
    public UUID getCustomerId() { return customerId; }
    public UUID getOfferId() { return offerId; }
    public UUID getLocationId() { return locationId; }
    public OrderStatus getStatus() { return status; }
    public int getQuantity() { return quantity; }
    public long getUnitPriceMinor() { return unitPriceMinor; }
    public String getPaymentMethod() { return paymentMethod; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getPickedUpAt() { return pickedUpAt; }
}
