package et.stockreserve.application.usecase;

import et.stockreserve.application.pipeline.RequestHandler;
import et.stockreserve.application.common.*;
import et.stockreserve.domain.model.Reservation;
import org.springframework.stereotype.Service;

@Service
public class ReserveStockHandler implements RequestHandler<ReserveStockCommand, Result<Reservation, ReservationError>> {
    // TODO D1: inject application ports via constructor; choose transaction boundary.
    @Override
    public Result<Reservation, ReservationError> handle(ReserveStockCommand request) {
        // TODO D1: Check existence, duplicate and availability; persist atomically.
        throw new UnsupportedOperationException("Exercise not implemented");
    }
}
