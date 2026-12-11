package et.stockreserve.domain.model;

public record Product(long id, String sku, String name, int totalStock, int availableStock, long version) {
    // TODO D1: enforce stock invariants; implement reserve, confirm and release operations.
}
