package kg.savebite.api.offers;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class OfferDtos {
    private OfferDtos() {}

    public record CreateOfferRequest(
            @NotNull UUID productId,
            @NotNull @Min(0) @Max(100) Integer discountPercent,
            @NotNull @Min(0) @Max(100) Integer maxDiscountPercent,
            @NotNull @Min(1) @Max(1000) Integer quantity,
            @NotNull Instant pickupStart,
            @NotNull Instant pickupEnd) {}

    public record OfferDto(UUID id, UUID locationId, UUID productId, String productName, OfferType type,
                           OfferStatus status, long basePriceMinor, long priceMinor, int quantityTotal,
                           int quantityReserved, int quantitySold, int quantityAvailable,
                           Instant pickupStart, Instant pickupEnd) {
        public static OfferDto from(Offer o, String productName) {
            return new OfferDto(o.getId(), o.getLocationId(), o.getProductId(), productName, o.getType(),
                    o.getStatus(), o.getBasePriceMinor(), o.getPriceMinor(), o.getQuantityTotal(),
                    o.getQuantityReserved(), o.getQuantitySold(), o.quantityAvailable(),
                    o.getPickupStart(), o.getPickupEnd());
        }
    }

    public record PublicOfferDto(UUID id, UUID locationId, UUID productId, String productName, OfferType type,
                                 OfferStatus status, long basePriceMinor, long priceMinor, int quantityTotal,
                                 int quantityReserved, int quantitySold, int quantityAvailable,
                                 Instant pickupStart, Instant pickupEnd, String locationName, String address,
                                 double latitude, double longitude, Double distanceKm, List<String> allergens) {}
}
