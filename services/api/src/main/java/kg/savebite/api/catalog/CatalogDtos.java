package kg.savebite.api.catalog;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public final class CatalogDtos {
    private CatalogDtos() {}

    public record CreateProductRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Size(max = 64) String sku,
            @Size(max = 64) String category,
            @Size(max = 1000) String composition,
            @Size(max = 20) List<@NotBlank @Size(max = 40) String> allergens,
            @NotNull @Min(1) Long basePriceMinor,
            @NotNull @Min(0) Long floorPriceMinor,
            @NotNull @Min(0) Long costPriceMinor) {}

    public record ProductDto(UUID id, UUID organizationId, String name, String sku, String category,
                             String composition, List<String> allergens, long basePriceMinor,
                             long floorPriceMinor, long costPriceMinor, boolean archived) {
        public static ProductDto from(Product p) {
            return new ProductDto(p.getId(), p.getOrganizationId(), p.getName(), p.getSku(), p.getCategory(),
                    p.getComposition(), p.getAllergenList(), p.getBasePriceMinor(), p.getFloorPriceMinor(),
                    p.getCostPriceMinor(), p.isArchived());
        }
    }

    public record ProductPage(List<ProductDto> items, int page, int size, long totalElements) {}
}
