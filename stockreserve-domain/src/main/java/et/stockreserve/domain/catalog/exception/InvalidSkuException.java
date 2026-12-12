package et.stockreserve.domain.catalog.exception;

public class InvalidSkuException extends RuntimeException {

  public InvalidSkuException(String message) {
    super(message);
  }
}