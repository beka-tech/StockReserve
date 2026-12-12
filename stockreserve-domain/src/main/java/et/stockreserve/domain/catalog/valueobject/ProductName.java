package et.stockreserve.domain.catalog.valueobject;

import et.stockreserve.domain.catalog.exception.InvalidProductException;

public record ProductName(String value) {

  private static final int MIN_LENGTH = 2;
  private static final int MAX_LENGTH = 200;

  public ProductName {

    if (value == null || value.isBlank()) {
      throw new InvalidProductException("Product name cannot be empty");
    }
    value = value.strip();

    int length = value.codePointCount(0, value.length());

    if (length < MIN_LENGTH || length > MAX_LENGTH) {
      throw new InvalidProductException("Product name must contain between "
          + MIN_LENGTH + "and" + MAX_LENGTH + "characters");
    }
  }

  public static ProductName of(String value) {
    return new ProductName(value);
  }

  @Override
  public String toString() {
    return value;
  }

}