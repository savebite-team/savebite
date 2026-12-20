package kg.savebite.api.orders;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import kg.savebite.api.offers.OfferRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Истечение броней и предложений. Каждый заказ обрабатывается в своей транзакции.
 * Безопасно при повторном запуске и при нескольких инстансах (блокировка строки + проверка статуса).
 * Для нескольких инстансов в проде стоит добавить ShedLock, чтобы не делать лишнюю работу.
 */
@Component
public class ExpiryJob {
    private static final Logger log = LoggerFactory.getLogger(ExpiryJob.class);

    private final OrderRepository orders;
    private final OrderService orderService;
    private final OfferRepository offers;
    private final Clock clock;

    public ExpiryJob(OrderRepository orders, OrderService orderService, OfferRepository offers, Clock clock) {
        this.orders = orders;
        this.orderService = orderService;
        this.offers = offers;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${savebite.jobs.expiry-delay-ms:60000}")
    public void run() {
        List<UUID> due = orders.findExpiredActiveIds(clock.instant(), PageRequest.of(0, 200));
        int expired = 0;
        for (UUID id : due) {
            if (orderService.expireIfDue(id)) {
                expired++;
            }
        }
        int offersExpired = offers.expireFinished(clock.instant());
        if (expired > 0 || offersExpired > 0) {
            log.info("Expired {} orders and {} offers", expired, offersExpired);
        }
    }
}
