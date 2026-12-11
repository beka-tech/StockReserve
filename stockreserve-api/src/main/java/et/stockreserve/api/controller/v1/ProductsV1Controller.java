package et.stockreserve.api.controller.v1;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/v1/products") // TODO D2: replace literal path with native versioned mapping.
public class ProductsV1Controller {
    // TODO D1: inject shared ListProductsHandler.
    @GetMapping
    public ResponseEntity<?> list() {
        // TODO D2: return the frozen items/totalCount contract.
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }
}
