package et.stockreserve.application.port;

import et.stockreserve.domain.model.Product;
import java.util.List;
import java.util.Optional;
public interface InventoryPort {
    List<Product> findAll();
    Optional<Product> findBySku(String sku);
    Optional<Product> findById(long id);
    void save(Product product);
    // TODO D1: decide how to support transactional concurrency control.
}
