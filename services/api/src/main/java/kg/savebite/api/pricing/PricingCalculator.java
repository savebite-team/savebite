package kg.savebite.api.pricing;

/**
 * Детерминированный расчёт цены со скидкой (Pricing V1).
 * Порядок: скидка ограничивается maxDiscount → цена считается от базовой → округляется вверх
 * до целого сома (не ниже точного значения) → поднимается до floor price.
 * Скидки не суммируются: на вход приходит одна итоговая скидка правила с наивысшим приоритетом.
 */
public final class PricingCalculator {
    private PricingCalculator() {}

    public enum LimitedBy { NONE, MAX_DISCOUNT, FLOOR_PRICE }

    public record Result(long priceMinor, double effectiveDiscountPercent, LimitedBy limitedBy) {}

    public static Result discounted(long basePriceMinor, long floorPriceMinor, int discountPercent,
                                    int maxDiscountPercent) {
        if (basePriceMinor <= 0) {
            throw new IllegalArgumentException("basePrice must be positive");
        }
        if (floorPriceMinor < 0 || floorPriceMinor > basePriceMinor) {
            throw new IllegalArgumentException("floorPrice must be within [0, basePrice]");
        }
        if (discountPercent < 0 || discountPercent > 100 || maxDiscountPercent < 0 || maxDiscountPercent > 100) {
            throw new IllegalArgumentException("percent must be within [0, 100]");
        }

        LimitedBy limitedBy = LimitedBy.NONE;
        int applied = discountPercent;
        if (applied > maxDiscountPercent) {
            applied = maxDiscountPercent;
            limitedBy = LimitedBy.MAX_DISCOUNT;
        }

        // basePrice * (100 - applied) / 100 с округлением вверх до тыйына, затем до целого сома.
        long exactMinor = Math.ceilDiv(Math.multiplyExact(basePriceMinor, (long) (100 - applied)), 100L);
        long price = Math.min(Math.ceilDiv(exactMinor, 100L) * 100L, basePriceMinor);

        if (price < floorPriceMinor) {
            price = floorPriceMinor;
            limitedBy = LimitedBy.FLOOR_PRICE;
        }

        double effective = Math.round((basePriceMinor - price) * 1000.0 / basePriceMinor) / 10.0;
        return new Result(price, effective, limitedBy);
    }
}
