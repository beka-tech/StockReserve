package et.stockreserve.infrastructure.persistence.repository;

import et.stockreserve.infrastructure.persistence.entity.ReservationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ReservationRepository extends JpaRepository<ReservationEntity, Long> {
    // TODO D1: add derived queries / locking queries as needed.
}
