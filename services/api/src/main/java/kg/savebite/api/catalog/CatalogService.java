package kg.savebite.api.catalog;

import java.time.Clock;
import java.util.UUID;
import kg.savebite.api.catalog.CatalogDtos.CreateProductRequest;
import kg.savebite.api.catalog.CatalogDtos.ProductDto;
import kg.savebite.api.catalog.CatalogDtos.ProductPage;
import kg.savebite.api.organization.AccessGuard;
import kg.savebite.api.shared.ApiException;
import kg.savebite.api.shared.CurrentUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {
    private final ProductRepository products;
    private final AccessGuard guard;
    private final Clock clock;

    public CatalogService(ProductRepository products, AccessGuard guard, Clock clock) {
        this.products = products;
        this.guard = guard;
        this.clock = clock;
    }

    @Transactional
    public ProductDto create(CurrentUser user, UUID organizationId, CreateProductRequest req) {
        guard.requireOrg(organizationId, user.id(), AccessGuard.MANAGE);
        if (req.floorPriceMinor() > req.basePriceMinor()) {
            throw ApiException.unprocessable("FLOOR_ABOVE_BASE", "Floor price must not exceed base price");
        }
        if (products.existsByOrganizationIdAndSku(organizationId, req.sku())) {
            throw ApiException.conflict("SKU_TAKEN", "SKU already exists in organization");
        }
        Product product = new Product(UUID.randomUUID(), organizationId, req.name().trim(), req.sku().trim(),
                req.category(), req.composition(), req.allergens(), req.basePriceMinor(), req.floorPriceMinor(),
                req.costPriceMinor(), clock.instant());
        return ProductDto.from(products.save(product));
    }

    @Transactional(readOnly = true)
    public ProductPage list(CurrentUser user, UUID organizationId, int page, int size) {
        guard.requireOrg(organizationId, user.id(), AccessGuard.OPERATE);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<Product> result = products.findByOrganizationIdAndArchivedFalse(organizationId,
                PageRequest.of(Math.max(page, 0), safeSize, Sort.by("name")));
        return new ProductPage(result.map(ProductDto::from).getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements());
    }

    /** Загрузка товара с проверкой, что он принадлежит организации филиала. */
    @Transactional(readOnly = true)
    public Product requireProductInOrg(UUID productId, UUID organizationId) {
        Product product = products.findById(productId).orElseThrow(() -> ApiException.notFound("Product"));
        if (!product.getOrganizationId().equals(organizationId)) {
            throw ApiException.notFound("Product");
        }
        if (product.isArchived()) {
            throw ApiException.unprocessable("PRODUCT_ARCHIVED", "Product is archived");
        }
        return product;
    }
}
