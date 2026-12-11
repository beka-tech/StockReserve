package et.stockreserve.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import et.stockreserve.domain.model.ReservationStatus;
@Entity
@Table(name = "reservations")
public class ReservationEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "product_id", nullable = false) private long productId;
    @Column(name = "customer_id", nullable = false) private long customerId;
    @Column(nullable = false) private int quantity;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16) private ReservationStatus status;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    protected ReservationEntity() {}
    // TODO D1: add constructors, accessors and status transitions.
}
