package kg.savebite.api.orders;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Машина состояний заказа.
 * RESERVED → CONFIRMED → READY → PICKED_UP; отмена и истечение только из активных состояний.
 */
public enum OrderStatus {
    RESERVED, CONFIRMED, READY, PICKED_UP, CANCELLED, EXPIRED, NO_SHOW;

    private static final Map<OrderStatus, Set<OrderStatus>> TRANSITIONS = Map.of(
            RESERVED, EnumSet.of(CONFIRMED, READY, PICKED_UP, CANCELLED, EXPIRED),
            CONFIRMED, EnumSet.of(READY, PICKED_UP, CANCELLED, EXPIRED),
            READY, EnumSet.of(PICKED_UP, CANCELLED, NO_SHOW),
            PICKED_UP, EnumSet.noneOf(OrderStatus.class),
            CANCELLED, EnumSet.noneOf(OrderStatus.class),
            EXPIRED, EnumSet.noneOf(OrderStatus.class),
            NO_SHOW, EnumSet.noneOf(OrderStatus.class));

    public boolean canTransitionTo(OrderStatus target) {
        return TRANSITIONS.get(this).contains(target);
    }

    /** Заказ ещё держит бронь на складе. */
    public boolean isActive() {
        return this == RESERVED || this == CONFIRMED || this == READY;
    }
}
