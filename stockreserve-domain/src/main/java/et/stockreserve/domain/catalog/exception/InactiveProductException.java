package et.stockreserve.domain.catalog.exception;

import java.util.UUID;

public class InactiveProductException extends RuntimeException {

  private final UUID productId;

  public InactiveProductException(UUID productId) {
    super("Product " + productId + " is not active");
    this.productId = productId;
  }

  public UUID getProductId() {
    return productId;
  }
}