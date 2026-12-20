package kg.savebite.api.orders;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import kg.savebite.api.auth.Role;
import kg.savebite.api.catalog.Product;
import kg.savebite.api.catalog.ProductRepository;
import kg.savebite.api.inventory.InventoryDtos.Consumption;
import kg.savebite.api.inventory.InventoryService;
import kg.savebite.api.offers.Offer;
import kg.savebite.api.offers.OfferRepository;
import kg.savebite.api.offers.OfferStatus;
import kg.savebite.api.orders.OrderDtos.OrderDto;
import kg.savebite.api.orders.OrderDtos.ReserveOrderRequest;
import kg.savebite.api.organization.AccessGuard;
import kg.savebite.api.organization.Location;
import kg.savebite.api.organization.MembershipRepository;
import kg.savebite.api.shared.ApiException;
import kg.savebite.api.shared.CurrentUser;
import kg.savebite.api.shared.Hashing;
import kg.savebite.api.shared.OutboxWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Бронирование и выдача.
 * Порядок блокировок везде одинаковый: заказ → партии → предложение. Это исключает взаимные блокировки.
 */
@Service
public class OrderService {
    private static final int LIST_LIMIT = 200;

    private final OrderRepository orders;
    private final OfferRepository offers;
    private final ProductRepository products;
    private final IdempotencyRepository idempotency;
    private final InventoryService inventory;
    private final MembershipRepository memberships;
    private final AccessGuard guard;
    private final PickupCodes pickupCodes;
    private final OutboxWriter outbox;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final Duration reservationTtl;

    public OrderService(OrderRepository orders, OfferRepository offers, ProductRepository products,
                        IdempotencyRepository idempotency, InventoryService inventory,
                        MembershipRepository memberships, AccessGuard guard, PickupCodes pickupCodes,
                        OutboxWriter outbox, JdbcTemplate jdbc, Clock clock,
                        @Value("${savebite.orders.reservation-ttl-minutes}") long ttlMinutes) {
        this.orders = orders;
        this.offers = offers;
        this.products = products;
        this.idempotency = idempotency;
        this.inventory = inventory;
        this.memberships = memberships;
        this.guard = guard;
        this.pickupCodes = pickupCodes;
        this.outbox = outbox;
        this.jdbc = jdbc;
        this.clock = clock;
        this.reservationTtl = Duration.ofMinutes(ttlMinutes);
    }

    @Transactional
    public OrderDto reserve(CurrentUser user, String idempotencyKey, ReserveOrderRequest req) {
        if (user.role() != Role.CUSTOMER) {
            throw ApiException.forbidden();
        }
        if (idempotencyKey == null || idempotencyKey.length() < 8 || idempotencyKey.length() > 100) {
            throw new ApiException(org.springframework.http.HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_REQUIRED",
                    "Idempotency-Key header (8-100 chars) is required");
        }
        String requestHash = Hashing.sha256Hex(req.offerId() + ":" + req.quantity());
        IdempotencyRecord.Key key = new IdempotencyRecord.Key(user.id(), idempotencyKey);
        Optional<IdempotencyRecord> previous = idempotency.findById(key);
        if (previous.isPresent()) {
            if (!previous.get().getRequestHash().equals(requestHash)) {
                throw ApiException.conflict("IDEMPOTENCY_KEY_REUSED", "Idempotency-Key was used with another body");
            }
            CustomerOrder existing = orders.findById(previous.get().getOrderId()).orElseThrow();
            return toDto(existing, productNameForOffer(existing.getOfferId()), true);
        }

        Offer offer = offers.findById(req.offerId()).orElseThrow(() -> ApiException.notFound("Offer"));
        Instant now = clock.instant();
        int updated = offers.tryReserve(offer.getId(), req.quantity(), now);
        if (updated == 0) {
            boolean stillOpen = offer.getStatus() == OfferStatus.ACTIVE && offer.getPickupEnd().isAfter(now);
            throw stillOpen
                    ? ApiException.conflict("OFFER_SOLD_OUT", "Not enough items left")
                    : ApiException.conflict("OFFER_NOT_AVAILABLE", "Offer is not available");
        }

        UUID orderId = UUID.randomUUID();
        Instant expiresAt = now.plus(reservationTtl);
        if (expiresAt.isAfter(offer.getPickupEnd())) {
            expiresAt = offer.getPickupEnd();
        }
        String code = pickupCodes.codeFor(orderId);
        CustomerOrder order = orders.save(new CustomerOrder(orderId, user.id(), offer.getId(), offer.getLocationId(),
                req.quantity(), offer.getPriceMinor(), pickupCodes.hashOf(code), now, expiresAt));
        idempotency.save(new IdempotencyRecord(key, requestHash, orderId, now));
        outbox.write("order", orderId, "order.reserved",
                "{\"orderId\":\"%s\",\"offerId\":\"%s\",\"quantity\":%d}".formatted(orderId, offer.getId(),
                        req.quantity()));
        return toDto(order, productNameForOffer(offer.getId()), true);
    }

    @Transactional(readOnly = true)
    public List<OrderDto> myOrders(CurrentUser user) {
        List<CustomerOrder> list = orders.findByCustomerIdOrderByCreatedAtDesc(user.id(), PageRequest.of(0, LIST_LIMIT));
        Map<UUID, String> names = productNames(list);
        return list.stream().map(o -> toDto(o, names.get(o.getOfferId()), true)).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderDto> locationOrders(CurrentUser user, UUID locationId) {
        guard.requireLocation(locationId, user.id(), AccessGuard.OPERATE);
        List<CustomerOrder> list = orders.findByLocationIdOrderByCreatedAtDesc(locationId, PageRequest.of(0, LIST_LIMIT));
        Map<UUID, String> names = productNames(list);
        return list.stream().map(o -> toDto(o, names.get(o.getOfferId()), false)).toList();
    }

    @Transactional
    public OrderDto cancel(CurrentUser user, UUID orderId) {
        CustomerOrder order = orders.lockById(orderId).orElseThrow(() -> ApiException.notFound("Order"));
        boolean isOwner = order.getCustomerId().equals(user.id());
        if (!isOwner) {
            guard.requireLocation(order.getLocationId(), user.id(), AccessGuard.OPERATE);
        }
        order.transitionTo(OrderStatus.CANCELLED);
        offers.release(order.getOfferId(), order.getQuantity(), clock.instant());
        outbox.write("order", orderId, "order.cancelled", "{\"orderId\":\"%s\"}".formatted(orderId));
        return toDto(order, productNameForOffer(order.getOfferId()), isOwner);
    }

    @Transactional
    public OrderDto markReady(CurrentUser user, UUID orderId) {
        CustomerOrder order = orders.lockById(orderId).orElseThrow(() -> ApiException.notFound("Order"));
        guard.requireLocation(order.getLocationId(), user.id(), AccessGuard.OPERATE);
        order.transitionTo(OrderStatus.READY);
        outbox.write("order", orderId, "order.ready", "{\"orderId\":\"%s\"}".formatted(orderId));
        return toDto(order, productNameForOffer(order.getOfferId()), false);
    }

    /**
     * Выдача по коду. Физический остаток уменьшается ровно один раз:
     * заказ блокируется, повторный вызов видит PICKED_UP и получает 409.
     */
    @Transactional
    public OrderDto fulfill(CurrentUser user, UUID locationId, String rawCode) {
        Location location = guard.requireLocation(locationId, user.id(), AccessGuard.OPERATE);
        CustomerOrder order = orders.lockByPickupCode(locationId, pickupCodes.hashOf(rawCode))
                .orElseThrow(() -> new ApiException(org.springframework.http.HttpStatus.NOT_FOUND,
                        "PICKUP_CODE_NOT_FOUND", "Pickup code not found for this location"));
        Instant now = clock.instant();
        if (order.getStatus() == OrderStatus.PICKED_UP) {
            throw ApiException.conflict("PICKUP_ALREADY_USED", "Order was already picked up");
        }
        if (!order.getStatus().isActive()) {
            throw ApiException.conflict("ORDER_NOT_PICKABLE", "Order is " + order.getStatus());
        }
        if (!now.isBefore(order.getExpiresAt())) {
            throw ApiException.conflict("ORDER_EXPIRED", "Reservation has expired");
        }
        Offer offer = offers.findById(order.getOfferId()).orElseThrow();
        if (now.isBefore(offer.getPickupStart())) {
            throw ApiException.conflict("PICKUP_TOO_EARLY", "Pickup window has not started yet");
        }

        Consumption consumption = inventory.consumeForPickup(locationId, offer.getProductId(), order.getQuantity(),
                order.getId(), user.id());
        // Статус меняем до UPDATE предложения: @Modifying-запрос сначала сбрасывает изменения в БД,
        // а потом очищает persistence context.
        order.markPickedUp(now, user.id());
        if (offers.markSold(offer.getId(), order.getQuantity()) != 1) {
            throw new IllegalStateException("Offer reservation counter is inconsistent for order " + order.getId());
        }
        jdbc.update("""
                INSERT INTO sales (id, organization_id, location_id, product_id, order_id, source, quantity,
                                   revenue_minor, cost_minor, sold_at)
                VALUES (?, ?, ?, ?, ?, 'MARKETPLACE', ?, ?, ?, ?)
                """, UUID.randomUUID(), location.getOrganizationId(), locationId, offer.getProductId(), order.getId(),
                order.getQuantity(), order.totalPriceMinor(), consumption.costMinor(), Timestamp.from(now));
        outbox.write("order", order.getId(), "order.picked_up", "{\"orderId\":\"%s\"}".formatted(order.getId()));
        return toDto(order, productNameForOffer(offer.getId()), false);
    }

    /** Вызывается планировщиком. Идемпотентно: повторный вызов для того же заказа ничего не делает. */
    @Transactional
    public boolean expireIfDue(UUID orderId) {
        CustomerOrder order = orders.lockById(orderId).orElse(null);
        Instant now = clock.instant();
        if (order == null || !order.getStatus().isActive() || order.getExpiresAt().isAfter(now)) {
            return false;
        }
        order.transitionTo(order.getStatus() == OrderStatus.READY ? OrderStatus.NO_SHOW : OrderStatus.EXPIRED);
        offers.release(order.getOfferId(), order.getQuantity(), now);
        outbox.write("order", orderId, "order.expired", "{\"orderId\":\"%s\"}".formatted(orderId));
        return true;
    }

    private OrderDto toDto(CustomerOrder o, String productName, boolean showCode) {
        String code = showCode && o.getStatus().isActive() ? pickupCodes.codeFor(o.getId()) : null;
        return new OrderDto(o.getId(), o.getOfferId(), o.getLocationId(), productName, o.getStatus(), o.getQuantity(),
                o.getUnitPriceMinor(), o.totalPriceMinor(), o.getPaymentMethod(), code, o.getCreatedAt(),
                o.getExpiresAt(), o.getPickedUpAt());
    }

    private String productNameForOffer(UUID offerId) {
        return offers.findById(offerId).flatMap(of -> products.findById(of.getProductId()))
                .map(Product::getName).orElse(null);
    }

    /** offerId → имя товара, двумя запросами вместо N+1. */
    private Map<UUID, String> productNames(List<CustomerOrder> list) {
        List<UUID> offerIds = list.stream().map(CustomerOrder::getOfferId).distinct().toList();
        Map<UUID, UUID> offerToProduct = offers.findAllById(offerIds).stream()
                .collect(Collectors.toMap(Offer::getId, Offer::getProductId));
        Map<UUID, String> productToName = products.findAllById(offerToProduct.values().stream().distinct().toList())
                .stream().collect(Collectors.toMap(Product::getId, Product::getName));
        return offerToProduct.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, e -> productToName.getOrDefault(e.getValue(), "")));
    }
}
