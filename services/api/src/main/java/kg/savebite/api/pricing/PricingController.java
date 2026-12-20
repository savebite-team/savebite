package kg.savebite.api.pricing;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import kg.savebite.api.shared.ApiException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/pricing")
public class PricingController {

    public record PricePreviewRequest(
            @NotNull @Min(1) Long basePriceMinor,
            @NotNull @Min(0) Long floorPriceMinor,
            @NotNull @Min(0) @Max(100) Integer discountPercent,
            @NotNull @Min(0) @Max(100) Integer maxDiscountPercent) {}

    @PostMapping("/preview")
    public PricingCalculator.Result preview(@Valid @RequestBody PricePreviewRequest req) {
        if (req.floorPriceMinor() > req.basePriceMinor()) {
            throw ApiException.unprocessable("FLOOR_ABOVE_BASE", "Floor price must not exceed base price");
        }
        return PricingCalculator.discounted(req.basePriceMinor(), req.floorPriceMinor(),
                req.discountPercent(), req.maxDiscountPercent());
    }
}
