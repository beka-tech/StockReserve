package et.stockreserve.infrastructure.persistence.repository;

import et.stockreserve.infrastructure.persistence.entity.ProductEntity;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ProductRepository extends JpaRepository<ProductEntity, Long> {
    // TODO D1: add derived queries / locking queries as needed.
}
