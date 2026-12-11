package et.stockreserve.application.usecase;

public record ReserveStockCommand(String sku, long customerId, int quantity) {
    // TODO D2: add relevant Bean Validation constraints.
}
