package et.stockreserve.api.controller.v2;

import et.stockreserve.application.usecase.ReserveStockCommand;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/v2/reservations") // TODO D2: native versioned mapping.
public class ReservationsController {
    // TODO D1: inject command and query handlers; map typed results to HTTP.
    @PostMapping public ResponseEntity<?> reserve(@RequestBody ReserveStockCommand command) { return todo(); }
    @GetMapping("/{id}") public ResponseEntity<?> get(@PathVariable long id) { return todo(); }
    @PostMapping("/{id}/confirm") public ResponseEntity<?> confirm(@PathVariable long id) { return todo(); }
    @PostMapping("/{id}/cancel") public ResponseEntity<?> cancel(@PathVariable long id) { return todo(); }
    private ResponseEntity<?> todo() { return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build(); }
}
