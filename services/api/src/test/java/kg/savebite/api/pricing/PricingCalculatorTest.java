package kg.savebite.api.pricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import kg.savebite.api.pricing.PricingCalculator.LimitedBy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PricingCalculatorTest {

    @Test
    void appliesDiscountFromBasePrice() {
        var r = PricingCalculator.discounted(20000, 5000, 30, 50);
        assertThat(r.priceMinor()).isEqualTo(14000);
        assertThat(r.limitedBy()).isEqualTo(LimitedBy.NONE);
        assertThat(r.effectiveDiscountPercent()).isEqualTo(30.0);
    }

    @Test
    void capsDiscountAtMaximum() {
        var r = PricingCalculator.discounted(20000, 0, 80, 50);
        assertThat(r.priceMinor()).isEqualTo(10000);
        assertThat(r.limitedBy()).isEqualTo(LimitedBy.MAX_DISCOUNT);
    }

    @Test
    void neverGoesBelowFloorPrice() {
        var r = PricingCalculator.discounted(20000, 15000, 50, 90);
        assertThat(r.priceMinor()).isEqualTo(15000);
        assertThat(r.limitedBy()).isEqualTo(LimitedBy.FLOOR_PRICE);
    }

    @ParameterizedTest
    @CsvSource({
            // base, discount, expected: округление вверх до целого сома
            "12345, 10, 11200",  // 111.105 сом -> 112 сом
            "9900,  33, 6700",   // 66.33 сом -> 67 сом
            "100,   50, 100",    // 0.5 сома -> 1 сом
            "150,    0, 150",    // без скидки цена не меняется, даже если она не кратна сому
    })
    void roundsUpToWholeSomButNeverAboveBase(long base, int discount, long expected) {
        assertThat(PricingCalculator.discounted(base, 0, discount, 100).priceMinor()).isEqualTo(expected);
    }

    @Test
    void fullDiscountWithZeroFloorGivesZero() {
        // OfferService отклоняет такую цену как PRICE_ZERO
        assertThat(PricingCalculator.discounted(10000, 0, 100, 100).priceMinor()).isZero();
    }

    @Test
    void rejectsInvalidInput() {
        assertThatThrownBy(() -> PricingCalculator.discounted(0, 0, 10, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PricingCalculator.discounted(100, 200, 10, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PricingCalculator.discounted(100, 0, 101, 10))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
