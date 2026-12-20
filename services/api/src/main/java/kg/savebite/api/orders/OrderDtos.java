package kg.savebite.api.orders;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class OrderDtos {
    private OrderDtos() {}

    public record ReserveOrderRequest(@NotNull UUID offerId, @NotNull @Min(1) @Max(10) Integer quantity) {}

    public record FulfillRequest(@NotBlank @Size(min = 6, max = 16) String pickupCode) {}

    public record OrderDto(UUID id, UUID offerId, UUID locationId, String productName, OrderStatus status,
                           int quantity, long unitPriceMinor, long totalPriceMinor, String paymentMethod,
                           String pickupCode, Instant createdAt, Instant expiresAt, Instant pickedUpAt) {}
}
