package et.stockreserve.infrastructure.persistence.adapter;

import et.stockreserve.application.port.ReservationPort;
import et.stockreserve.domain.model.Reservation;
import et.stockreserve.domain.model.ReservationStatus;
import java.util.Optional;
import org.springframework.stereotype.Component;
@Component
public class JpaReservationAdapter implements ReservationPort {
    // TODO D1: inject repositories, map entities and implement each port method.
    @Override public Optional<Reservation> findById(long id) { throw new UnsupportedOperationException("Exercise not implemented"); }
    @Override public boolean existsActive(long productId, long customerId) { throw new UnsupportedOperationException("Exercise not implemented"); }
    @Override public Reservation create(long productId, long customerId, int quantity) { throw new UnsupportedOperationException("Exercise not implemented"); }
    @Override public void updateStatus(long id, ReservationStatus status) { throw new UnsupportedOperationException("Exercise not implemented"); }
}
