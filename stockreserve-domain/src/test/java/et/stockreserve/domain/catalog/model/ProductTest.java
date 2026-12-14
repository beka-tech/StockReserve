package et.stockreserve.domain.catalog.model;

import et.stockreserve.domain.catalog.event.ProductPriceChanged;
import et.stockreserve.domain.catalog.exception.InvalidProductException;
import et.stockreserve.domain.catalog.valueobject.ProductName;
import et.stockreserve.domain.catalog.valueobject.Sku;
import et.stockreserve.domain.shared.valueobject.Money;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductTest {

  private Product createProduct() {
    return createProduct(null);
  }

  private Product createProduct(String description) {
    return Product.register(
        UUID.randomUUID(),
        new Sku("NB-001"),
        ProductName.of("Notebook"),
        Money.of("100", "ETB"),
        UUID.randomUUID(),
        UUID.randomUUID(),
        description);
  }

  @Test
  void shouldRejectCurrencyChange() {
    Product product = createProduct();
    product.pullDomainEvents();

    assertThrows(IllegalArgumentException.class,
        () -> product.changePrice(Money.of("100", "USD")));

    assertEquals(Money.of("100", "ETB"), product.getPrice());
    assertTrue(product.pullDomainEvents().isEmpty());
  }

  @Test
  void shouldAllowPriceChangeWithSameCurrency() {
    Product product = createProduct();
    product.pullDomainEvents();
    Money newPrice = Money.of("150", "ETB");

    product.changePrice(newPrice);

    assertEquals(newPrice, product.getPrice());
    var events = product.pullDomainEvents();
    assertEquals(1, events.size());
    var event = assertInstanceOf(ProductPriceChanged.class, events.get(0));
    assertEquals(product.getId(), event.productId());
    assertEquals(Money.of("100", "ETB"), event.oldPrice());
    assertEquals(newPrice, event.newPrice());
  }

  @Test
  void shouldAcceptMaximumDescriptionLength() {
    Product product = createProduct();
    String description = "A".repeat(2000);

    product.changeDescription(description);

    assertEquals(description, product.getDescription());
  }

  @Test
  void shouldRejectDescriptionAboveMaximumLength() {
    Product product = createProduct();
    product.changeDescription("Notebook");

    assertThrows(InvalidProductException.class,
        () -> product.changeDescription("A".repeat(2001)));

    assertEquals("Notebook", product.getDescription());
  }

  @Test
  void shouldRejectOversizedDescriptionAtRegistration() {
    assertThrows(InvalidProductException.class, () -> createProduct("A".repeat(2001)));
  }
}
