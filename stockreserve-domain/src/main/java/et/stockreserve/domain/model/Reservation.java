package et.stockreserve.domain.model;

import java.time.Instant;
public record Reservation(long id, long productId, long customerId, int quantity,
                          ReservationStatus status, Instant createdAt) {
    // TODO D1: enforce valid state transitions and positive quantity.
}
