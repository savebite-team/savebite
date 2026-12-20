package kg.savebite.api.catalog;

import jakarta.validation.Valid;
import java.util.UUID;
import kg.savebite.api.catalog.CatalogDtos.CreateProductRequest;
import kg.savebite.api.catalog.CatalogDtos.ProductDto;
import kg.savebite.api.catalog.CatalogDtos.ProductPage;
import kg.savebite.api.shared.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/products")
public class CatalogController {
    private final CatalogService service;

    public CatalogController(CatalogService service) {
        this.service = service;
    }

    @GetMapping
    public ProductPage list(@PathVariable UUID organizationId,
                            @RequestParam(defaultValue = "0") int page,
                            @RequestParam(defaultValue = "20") int size) {
        return service.list(CurrentUser.get(), organizationId, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductDto create(@PathVariable UUID organizationId, @Valid @RequestBody CreateProductRequest request) {
        return service.create(CurrentUser.get(), organizationId, request);
    }
}
