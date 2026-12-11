package et.stockreserve.application.usecase;

import et.stockreserve.application.pipeline.RequestHandler;
import et.stockreserve.application.common.*;
import et.stockreserve.domain.model.Product;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ListProductsHandler implements RequestHandler<ListProductsQuery, List<Product>> {
    // TODO D1: inject application ports via constructor; choose transaction boundary.
    @Override
    public List<Product> handle(ListProductsQuery request) {
        // TODO D1: Read inventory through InventoryPort.
        throw new UnsupportedOperationException("Exercise not implemented");
    }
}
