package et.stockreserve.application.usecase;

import et.stockreserve.application.pipeline.RequestHandler;
import et.stockreserve.application.common.*;
import et.stockreserve.domain.model.Reservation;
import org.springframework.stereotype.Service;

@Service
public class GetReservationHandler implements RequestHandler<GetReservationQuery, Result<Reservation, ReservationError>> {
    // TODO D1: inject application ports via constructor; choose transaction boundary.
    @Override
    public Result<Reservation, ReservationError> handle(GetReservationQuery request) {
        // TODO D1: Read by ID; return typed not-found result.
        throw new UnsupportedOperationException("Exercise not implemented");
    }
}
