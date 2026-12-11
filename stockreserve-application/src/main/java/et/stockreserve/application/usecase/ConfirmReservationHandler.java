package et.stockreserve.application.usecase;

import et.stockreserve.application.pipeline.RequestHandler;
import et.stockreserve.application.common.*;
import et.stockreserve.domain.model.Reservation;
import org.springframework.stereotype.Service;

@Service
public class ConfirmReservationHandler implements RequestHandler<ConfirmReservationCommand, Result<Reservation, ReservationError>> {
    // TODO D1: inject application ports via constructor; choose transaction boundary.
    @Override
    public Result<Reservation, ReservationError> handle(ConfirmReservationCommand request) {
        // TODO D1: Check current status; confirm and update total stock atomically.
        throw new UnsupportedOperationException("Exercise not implemented");
    }
}
