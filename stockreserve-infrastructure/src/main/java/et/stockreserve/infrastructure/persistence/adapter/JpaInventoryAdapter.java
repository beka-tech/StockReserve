package et.stockreserve.infrastructure.persistence.adapter;

import et.stockreserve.application.port.InventoryPort;
import et.stockreserve.domain.model.Product;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
@Component
public class JpaInventoryAdapter implements InventoryPort {
    // TODO D1: inject repositories, map entities and implement each port method.
    @Override public List<Product> findAll() { throw new UnsupportedOperationException("Exercise not implemented"); }
    @Override public Optional<Product> findBySku(String sku) { throw new UnsupportedOperationException("Exercise not implemented"); }
    @Override public Optional<Product> findById(long id) { throw new UnsupportedOperationException("Exercise not implemented"); }
    @Override public void save(Product product) { throw new UnsupportedOperationException("Exercise not implemented"); }
}
