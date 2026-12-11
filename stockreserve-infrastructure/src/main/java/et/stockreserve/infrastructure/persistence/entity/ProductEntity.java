package et.stockreserve.infrastructure.persistence.entity;

import jakarta.persistence.*;
@Entity
@Table(name = "products")
public class ProductEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, unique = true, length = 64) private String sku;
    @Column(nullable = false, length = 200) private String name;
    @Column(name = "total_stock", nullable = false) private int totalStock;
    @Column(name = "available_stock", nullable = false) private int availableStock;
    @Version @Column(nullable = false) private long version;
    protected ProductEntity() {}
    // TODO D1: add accessors and mutation methods; map to/from Product without bypassing optimistic locking.
}
