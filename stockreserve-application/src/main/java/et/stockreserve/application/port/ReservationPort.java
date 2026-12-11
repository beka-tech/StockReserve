package et.stockreserve.application.port;

import et.stockreserve.domain.model.Reservation;
import et.stockreserve.domain.model.ReservationStatus;
import java.util.Optional;
public interface ReservationPort {
    Optional<Reservation> findById(long id);
    boolean existsActive(long productId, long customerId);
    Reservation create(long productId, long customerId, int quantity);
    void updateStatus(long id, ReservationStatus status);
}
