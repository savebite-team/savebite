package kg.savebite.api.orders;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import kg.savebite.api.orders.OrderDtos.FulfillRequest;
import kg.savebite.api.orders.OrderDtos.OrderDto;
import kg.savebite.api.orders.OrderDtos.ReserveOrderRequest;
import kg.savebite.api.shared.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class OrderController {
    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderDto reserve(@RequestHeader("Idempotency-Key") String idempotencyKey,
                            @Valid @RequestBody ReserveOrderRequest request) {
        return service.reserve(CurrentUser.get(), idempotencyKey, request);
    }

    @GetMapping("/orders/my")
    public List<OrderDto> my() {
        return service.myOrders(CurrentUser.get());
    }

    @PostMapping("/orders/{orderId}/cancel")
    public OrderDto cancel(@PathVariable UUID orderId) {
        return service.cancel(CurrentUser.get(), orderId);
    }

    @PostMapping("/orders/{orderId}/ready")
    public OrderDto ready(@PathVariable UUID orderId) {
        return service.markReady(CurrentUser.get(), orderId);
    }

    @GetMapping("/locations/{locationId}/orders")
    public List<OrderDto> locationOrders(@PathVariable UUID locationId) {
        return service.locationOrders(CurrentUser.get(), locationId);
    }

    @PostMapping("/locations/{locationId}/fulfillments")
    public OrderDto fulfill(@PathVariable UUID locationId, @Valid @RequestBody FulfillRequest request) {
        return service.fulfill(CurrentUser.get(), locationId, request.pickupCode());
    }
}
