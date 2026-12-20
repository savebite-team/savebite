package kg.savebite.api.inventory;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import kg.savebite.api.inventory.InventoryDtos.BatchDto;
import kg.savebite.api.inventory.InventoryDtos.ReceiveBatchRequest;
import kg.savebite.api.inventory.InventoryDtos.StockItem;
import kg.savebite.api.shared.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/locations/{locationId}")
public class InventoryController {
    private final InventoryService service;

    public InventoryController(InventoryService service) {
        this.service = service;
    }

    @PostMapping("/batches")
    @ResponseStatus(HttpStatus.CREATED)
    public BatchDto receive(@PathVariable UUID locationId, @Valid @RequestBody ReceiveBatchRequest request) {
        return service.receive(CurrentUser.get(), locationId, request);
    }

    @GetMapping("/stock")
    public List<StockItem> stock(@PathVariable UUID locationId) {
        return service.stock(CurrentUser.get(), locationId);
    }
}
