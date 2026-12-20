package kg.savebite.api.orders;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import org.junit.jupiter.api.Test;

class OrderStatusTest {

    @Test
    void happyPath() {
        assertThat(OrderStatus.RESERVED.canTransitionTo(OrderStatus.CONFIRMED)).isTrue();
        assertThat(OrderStatus.CONFIRMED.canTransitionTo(OrderStatus.READY)).isTrue();
        assertThat(OrderStatus.READY.canTransitionTo(OrderStatus.PICKED_UP)).isTrue();
    }

    @Test
    void terminalStatesHaveNoExits() {
        for (OrderStatus terminal : EnumSet.of(OrderStatus.PICKED_UP, OrderStatus.CANCELLED,
                OrderStatus.EXPIRED, OrderStatus.NO_SHOW)) {
            for (OrderStatus target : OrderStatus.values()) {
                assertThat(terminal.canTransitionTo(target)).as(terminal + " -> " + target).isFalse();
            }
            assertThat(terminal.isActive()).isFalse();
        }
    }

    @Test
    void pickedUpOrderCannotBeCancelledOrPickedAgain() {
        assertThat(OrderStatus.PICKED_UP.canTransitionTo(OrderStatus.CANCELLED)).isFalse();
        assertThat(OrderStatus.PICKED_UP.canTransitionTo(OrderStatus.PICKED_UP)).isFalse();
    }

    @Test
    void noShowOnlyFromReady() {
        assertThat(OrderStatus.READY.canTransitionTo(OrderStatus.NO_SHOW)).isTrue();
        assertThat(OrderStatus.RESERVED.canTransitionTo(OrderStatus.NO_SHOW)).isFalse();
    }

    @Test
    void transitionToInvalidStateThrows() {
        var order = new CustomerOrder(java.util.UUID.randomUUID(), java.util.UUID.randomUUID(),
                java.util.UUID.randomUUID(), java.util.UUID.randomUUID(), 1, 100, "h",
                java.time.Instant.EPOCH, java.time.Instant.EPOCH.plusSeconds(60));
        order.transitionTo(OrderStatus.CANCELLED);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> order.transitionTo(OrderStatus.PICKED_UP))
                .isInstanceOf(kg.savebite.api.shared.ApiException.class);
    }
}
