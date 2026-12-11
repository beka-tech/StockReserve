package et.stockreserve.domain.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
class ReservationStatusTest {
    @Test void exposesThreeStates() { assertEquals(3, ReservationStatus.values().length); }
}
