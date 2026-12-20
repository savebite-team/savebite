package kg.savebite.api.offers;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import kg.savebite.api.catalog.CatalogService;
import kg.savebite.api.catalog.Product;
import kg.savebite.api.catalog.ProductRepository;
import kg.savebite.api.inventory.InventoryService;
import kg.savebite.api.offers.OfferDtos.CreateOfferRequest;
import kg.savebite.api.offers.OfferDtos.OfferDto;
import kg.savebite.api.offers.OfferDtos.PublicOfferDto;
import kg.savebite.api.organization.AccessGuard;
import kg.savebite.api.organization.Location;
import kg.savebite.api.organization.LocationRepository;
import kg.savebite.api.pricing.PricingCalculator;
import kg.savebite.api.shared.ApiException;
import kg.savebite.api.shared.CurrentUser;
import kg.savebite.api.shared.OutboxWriter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OfferService {
    private static final int PUBLIC_LIMIT = 100;

    private final OfferRepository offers;
    private final LocationRepository locations;
    private final ProductRepository products;
    private final CatalogService catalog;
    private final InventoryService inventory;
    private final AccessGuard guard;
    private final OutboxWriter outbox;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public OfferService(OfferRepository offers, LocationRepository locations, ProductRepository products,
                        CatalogService catalog, InventoryService inventory, AccessGuard guard, OutboxWriter outbox,
                        JdbcTemplate jdbc, Clock clock) {
        this.offers = offers;
        this.locations = locations;
        this.products = products;
        this.catalog = catalog;
        this.inventory = inventory;
        this.guard = guard;
        this.outbox = outbox;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /**
     * Allocation policy: предложение «выделяет» себе единицы остатка филиала.
     * Сумма (total - sold) всех активных предложений по товару не превышает непросроченный onHand.
     * Филиал блокируется, чтобы два менеджера не выделили один и тот же остаток одновременно.
     */
    @Transactional
    public OfferDto create(CurrentUser user, UUID locationId, CreateOfferRequest req) {
        guard.requireLocation(locationId, user.id(), AccessGuard.MANAGE);
        Location location = locations.lockById(locationId).orElseThrow(() -> ApiException.notFound("Location"));
        Product product = catalog.requireProductInOrg(req.productId(), location.getOrganizationId());

        Instant now = clock.instant();
        if (!req.pickupEnd().isAfter(req.pickupStart()) || !req.pickupEnd().isAfter(now)) {
            throw ApiException.unprocessable("INVALID_PICKUP_WINDOW", "Pickup window must end in the future");
        }
        int available = inventory.availableForAllocation(locationId, product.getId());
        if (req.quantity() > available) {
            throw ApiException.conflict("INSUFFICIENT_STOCK",
                    "Only " + Math.max(available, 0) + " units available for new offers");
        }
        PricingCalculator.Result price = PricingCalculator.discounted(product.getBasePriceMinor(),
                product.getFloorPriceMinor(), req.discountPercent(), req.maxDiscountPercent());
        if (price.priceMinor() <= 0) {
            throw ApiException.unprocessable("PRICE_ZERO", "Resulting price must be positive");
        }
        Offer offer = offers.save(new Offer(UUID.randomUUID(), locationId, product.getId(),
                product.getBasePriceMinor(), price.priceMinor(), req.quantity(), req.pickupStart(), req.pickupEnd(),
                user.id(), now));
        outbox.write("offer", offer.getId(), "offer.published",
                "{\"offerId\":\"%s\",\"locationId\":\"%s\"}".formatted(offer.getId(), locationId));
        return OfferDto.from(offer, product.getName());
    }

    @Transactional(readOnly = true)
    public List<OfferDto> listForLocation(CurrentUser user, UUID locationId) {
        guard.requireLocation(locationId, user.id(), AccessGuard.OPERATE);
        List<Offer> list = offers.findByLocationIdOrderByCreatedAtDesc(locationId);
        Map<UUID, String> names = products.findAllById(list.stream().map(Offer::getProductId).distinct().toList())
                .stream().collect(Collectors.toMap(Product::getId, Product::getName, (a, b) -> a));
        return list.stream().map(o -> OfferDto.from(o, names.getOrDefault(o.getProductId(), ""))).toList();
    }

    @Transactional
    public OfferDto pause(CurrentUser user, UUID offerId) {
        Offer offer = offers.findById(offerId).orElseThrow(() -> ApiException.notFound("Offer"));
        guard.requireLocation(offer.getLocationId(), user.id(), AccessGuard.MANAGE);
        offer.pause();
        String name = products.findById(offer.getProductId()).map(Product::getName).orElse("");
        return OfferDto.from(offer, name);
    }

    /** Публичная лента. Без координат — сортировка по окончанию окна выдачи. */
    @Transactional(readOnly = true)
    public List<PublicOfferDto> publicFeed(Double lat, Double lng, double radiusKm) {
        Timestamp now = Timestamp.from(clock.instant());
        boolean geo = lat != null && lng != null;
        double radiusMeters = Math.min(Math.max(radiusKm, 0.1), 50) * 1000;
        String distanceExpr = geo
                ? "ST_Distance(l.geo, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography) / 1000.0"
                : "NULL::double precision";
        String geoFilter = geo
                ? "AND ST_DWithin(l.geo, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, ?)"
                : "";
        String order = geo ? "distance_km ASC, o.pickup_end ASC" : "o.pickup_end ASC";
        String sql = """
                SELECT o.*, p.name AS product_name, p.allergens, l.name AS location_name, l.address,
                       l.latitude, l.longitude, %s AS distance_km
                  FROM offers o
                  JOIN locations l ON l.id = o.location_id
                  JOIN products p ON p.id = o.product_id
                 WHERE o.status = 'ACTIVE' AND o.pickup_end > ? %s
                 ORDER BY %s
                 LIMIT %d
                """.formatted(distanceExpr, geoFilter, order, PUBLIC_LIMIT);
        Object[] params = geo
                ? new Object[] {lng, lat, now, lng, lat, radiusMeters}
                : new Object[] {now};
        return jdbc.query(sql, (rs, i) -> {
            int total = rs.getInt("quantity_total");
            int reserved = rs.getInt("quantity_reserved");
            int sold = rs.getInt("quantity_sold");
            String allergens = rs.getString("allergens");
            double distance = rs.getDouble("distance_km");
            Double distanceKm = rs.wasNull() ? null : Math.round(distance * 10) / 10.0;
            return new PublicOfferDto(rs.getObject("id", UUID.class), rs.getObject("location_id", UUID.class),
                    rs.getObject("product_id", UUID.class), rs.getString("product_name"),
                    OfferType.valueOf(rs.getString("type")), OfferStatus.valueOf(rs.getString("status")),
                    rs.getLong("base_price_minor"), rs.getLong("price_minor"), total, reserved, sold,
                    total - reserved - sold, rs.getTimestamp("pickup_start").toInstant(),
                    rs.getTimestamp("pickup_end").toInstant(), rs.getString("location_name"),
                    rs.getString("address"), rs.getDouble("latitude"), rs.getDouble("longitude"), distanceKm,
                    allergens == null || allergens.isBlank() ? List.of() : Arrays.asList(allergens.split(",")));
        }, params);
    }

    /** Нужен заказам: загрузить предложение без проверки прав (права проверяет вызывающий). */
    @Transactional(readOnly = true)
    public Map<UUID, Offer> loadAll(List<UUID> ids) {
        return offers.findAllById(ids).stream().collect(Collectors.toMap(Offer::getId, Function.identity()));
    }
}
