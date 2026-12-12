package et.stockreserve.domain.catalog.valueobject;

import et.stockreserve.domain.catalog.exception.InvalidSkuException;
import java.util.Locale;

public record Sku(String value) {

  public Sku {
    if (value == null || value.isBlank()) {
      throw new InvalidSkuException(
          "SKU cannot be empty");
    }

    value = value.strip().toUpperCase(Locale.ROOT);

    if (!value.matches("[A-Z0-9-]{3,50}")) {
      throw new InvalidSkuException(
          "Invalid SKU format");
    }
  }
}