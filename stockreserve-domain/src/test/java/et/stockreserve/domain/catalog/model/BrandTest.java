package et.stockreserve.domain.catalog.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class BrandTest {

  @Test
  void shouldRejectNullBrandIdentity() {
    assertThrows(NullPointerException.class, () -> new Brand(null, "Samsung"));
  }

  @Test
  void shouldAcceptMaximumBrandNameLength() {
    String name = "A".repeat(100);

    Brand brand = new Brand(UUID.randomUUID(), name);

    assertEquals(name, brand.getName());
  }
}
