package kg.savebite.api.inventory;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public final class InventoryDtos {
    private InventoryDtos() {}

    public record ReceiveBatchRequest(
            @NotNull UUID productId,
            @NotNull @Min(1) @Max(100000) Integer quantity,
            @NotNull Instant sellBy,
            @NotNull @Min(0) Long unitCostMinor) {}

    public record BatchDto(UUID id, UUID locationId, UUID productId, int quantityReceived, int quantityOnHand,
                           Instant sellBy, Instant receivedAt) {
        static BatchDto from(InventoryBatch b) {
            return new BatchDto(b.getId(), b.getLocationId(), b.getProductId(), b.getQuantityReceived(),
                    b.getQuantityOnHand(), b.getSellBy(), b.getReceivedAt());
        }
    }

    public record StockItem(UUID productId, String productName, int onHand, int allocated, int reserved,
                            int available, Instant nearestSellBy) {}

    /** Результат физического списания при выдаче. */
    public record Consumption(int quantity, long costMinor) {}
}
