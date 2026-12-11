package et.stockreserve.api.controller.v2;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/v2/products") // TODO D2: replace literal path with native versioned mapping.
public class ProductsV2Controller {
    // TODO D1: inject shared ListProductsHandler.
    @GetMapping
    public ResponseEntity<?> list() {
        // TODO D2: return the data/meta/links envelope.
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }
}
