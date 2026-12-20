package kg.savebite.api.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Сквозной P0-сценарий на настоящем PostgreSQL+PostGIS (не H2).
 * Без Docker тест пропускается, а не «проходит».
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class P0FlowIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(
            DockerImageName.parse("postgis/postgis:16-3.4").asCompatibleSubstituteFor("postgres"));

    @Autowired
    TestRestTemplate http;

    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<List<Map<String, Object>>> LIST = new ParameterizedTypeReference<>() {};

    @Test
    void ownerPublishesOfferCustomerReservesStaffFulfillsOnce() throws Exception {
        String owner = register("owner@test.kg", "BUSINESS");
        String orgId = (String) post(owner, "/api/v1/organizations", Map.of("name", "Нан Бакери"), null).getBody().get("id");
        String locationId = (String) post(owner, "/api/v1/organizations/" + orgId + "/locations",
                Map.of("name", "Центр", "address", "Чуй 100", "latitude", 42.8746, "longitude", 74.5698), null)
                .getBody().get("id");
        String productId = (String) post(owner, "/api/v1/organizations/" + orgId + "/products",
                Map.of("name", "Круассан", "sku", "CR-1", "basePriceMinor", 12000, "floorPriceMinor", 6000,
                        "costPriceMinor", 4000, "allergens", List.of("gluten", "milk")), null)
                .getBody().get("id");

        Instant sellBy = Instant.now().plus(1, ChronoUnit.DAYS);
        assertThat(post(owner, "/api/v1/locations/" + locationId + "/batches",
                Map.of("productId", productId, "quantity", 3, "sellBy", sellBy.toString(), "unitCostMinor", 4000), null)
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);

        // Нельзя выделить в предложения больше, чем есть на полке
        assertThat(post(owner, "/api/v1/locations/" + locationId + "/offers",
                offerBody(productId, 4), null).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        ResponseEntity<Map<String, Object>> offer = post(owner, "/api/v1/locations/" + locationId + "/offers",
                offerBody(productId, 1), null);
        assertThat(offer.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(offer.getBody().get("priceMinor")).isEqualTo(8400); // 30% от 120 сом
        String offerId = (String) offer.getBody().get("id");

        // Гонка за последнюю единицу: ровно один успех, остальные 409
        List<String> customers = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            customers.add(register("c" + i + "@test.kg", "CUSTOMER"));
        }
        ExecutorService pool = Executors.newFixedThreadPool(customers.size());
        CountDownLatch start = new CountDownLatch(1);
        List<Future<ResponseEntity<Map<String, Object>>>> results = new ArrayList<>();
        for (String c : customers) {
            Callable<ResponseEntity<Map<String, Object>>> call = () -> {
                start.await();
                return post(c, "/api/v1/orders", Map.of("offerId", offerId, "quantity", 1), UUID.randomUUID().toString());
            };
            results.add(pool.submit(call));
        }
        start.countDown();
        List<ResponseEntity<Map<String, Object>>> responses = new ArrayList<>();
        for (var f : results) {
            responses.add(f.get());
        }
        pool.shutdown();
        assertThat(responses).filteredOn(r -> r.getStatusCode() == HttpStatus.CREATED).hasSize(1);
        assertThat(responses).filteredOn(r -> r.getStatusCode() == HttpStatus.CONFLICT).hasSize(4);

        Map<String, Object> order = responses.stream().filter(r -> r.getStatusCode() == HttpStatus.CREATED)
                .findFirst().orElseThrow().getBody();
        String code = (String) order.get("pickupCode");
        assertThat(code).hasSize(8);

        // Сотрудник другой организации не может выдать заказ (tenant isolation)
        String stranger = register("stranger@test.kg", "BUSINESS");
        assertThat(post(stranger, "/api/v1/locations/" + locationId + "/fulfillments",
                Map.of("pickupCode", code), null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // Выдача: остаток уменьшается один раз
        var first = post(owner, "/api/v1/locations/" + locationId + "/fulfillments", Map.of("pickupCode", code), null);
        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(first.getBody().get("status")).isEqualTo("PICKED_UP");

        var second = post(owner, "/api/v1/locations/" + locationId + "/fulfillments", Map.of("pickupCode", code), null);
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(second.getBody().get("code")).isEqualTo("PICKUP_ALREADY_USED");

        List<Map<String, Object>> stock = getList(owner, "/api/v1/locations/" + locationId + "/stock");
        assertThat(stock).singleElement().satisfies(s -> {
            assertThat(s.get("onHand")).isEqualTo(2);
            assertThat(s.get("reserved")).isEqualTo(0);
        });

        LocalDate today = LocalDate.now(ZoneId.of("Asia/Bishkek"));
        Map<String, Object> summary = get(owner, "/api/v1/organizations/" + orgId + "/analytics/summary?from="
                + today.minusDays(1) + "&to=" + today.plusDays(1));
        assertThat(summary.get("grossSalesMinor")).isEqualTo(8400);
        assertThat(summary.get("costOfGoodsMinor")).isEqualTo(4000);
        assertThat(summary.get("ordersFulfilled")).isEqualTo(1);
    }

    @Test
    void idempotencyKeyReturnsSameOrderAndRejectsDifferentBody() {
        String owner = register("owner2@test.kg", "BUSINESS");
        String orgId = (String) post(owner, "/api/v1/organizations", Map.of("name", "Кофейня"), null).getBody().get("id");
        String locationId = (String) post(owner, "/api/v1/organizations/" + orgId + "/locations",
                Map.of("name", "Восток", "address", "Тунгуч 1", "latitude", 42.85, "longitude", 74.66), null)
                .getBody().get("id");
        String productId = (String) post(owner, "/api/v1/organizations/" + orgId + "/products",
                Map.of("name", "Самса", "sku", "S-1", "basePriceMinor", 8000, "floorPriceMinor", 4000,
                        "costPriceMinor", 2500), null).getBody().get("id");
        post(owner, "/api/v1/locations/" + locationId + "/batches", Map.of("productId", productId, "quantity", 5,
                "sellBy", Instant.now().plus(1, ChronoUnit.DAYS).toString(), "unitCostMinor", 2500), null);
        String offerId = (String) post(owner, "/api/v1/locations/" + locationId + "/offers",
                offerBody(productId, 5), null).getBody().get("id");

        String customer = register("idem@test.kg", "CUSTOMER");
        String key = UUID.randomUUID().toString();
        var a = post(customer, "/api/v1/orders", Map.of("offerId", offerId, "quantity", 2), key);
        var b = post(customer, "/api/v1/orders", Map.of("offerId", offerId, "quantity", 2), key);
        assertThat(a.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(b.getBody().get("id")).isEqualTo(a.getBody().get("id"));

        var c = post(customer, "/api/v1/orders", Map.of("offerId", offerId, "quantity", 3), key);
        assertThat(c.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(c.getBody().get("code")).isEqualTo("IDEMPOTENCY_KEY_REUSED");

        // Отмена освобождает бронь
        var cancelled = post(customer, "/api/v1/orders/" + a.getBody().get("id") + "/cancel", Map.of(), null);
        assertThat(cancelled.getBody().get("status")).isEqualTo("CANCELLED");
        List<Map<String, Object>> offers = getList(owner, "/api/v1/locations/" + locationId + "/offers");
        assertThat(offers.get(0).get("quantityReserved")).isEqualTo(0);
    }

    private Map<String, Object> offerBody(String productId, int qty) {
        Instant now = Instant.now();
        return Map.of("productId", productId, "discountPercent", 30, "maxDiscountPercent", 50, "quantity", qty,
                "pickupStart", now.minus(1, ChronoUnit.MINUTES).toString(),
                "pickupEnd", now.plus(3, ChronoUnit.HOURS).toString());
    }

    private String register(String email, String type) {
        var res = http.exchange("/api/v1/auth/register", HttpMethod.POST, new HttpEntity<>(Map.of("email", email,
                "password", "password123", "fullName", "Test " + email, "accountType", type)), MAP);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return (String) res.getBody().get("accessToken");
    }

    private ResponseEntity<Map<String, Object>> post(String token, String url, Object body, String idemKey) {
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        if (idemKey != null) {
            h.set("Idempotency-Key", idemKey);
        }
        return http.exchange(url, HttpMethod.POST, new HttpEntity<>(body, h), MAP);
    }

    private Map<String, Object> get(String token, String url) {
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        return http.exchange(url, HttpMethod.GET, new HttpEntity<>(h), MAP).getBody();
    }

    private List<Map<String, Object>> getList(String token, String url) {
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        return http.exchange(url, HttpMethod.GET, new HttpEntity<>(h), LIST).getBody();
    }
}
