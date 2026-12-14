package et.stockreserve.domain.catalog.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class CategoryTest {

  @Test
  void shouldRejectCategoryNameAboveMaximumLength() {
    UUID id = UUID.randomUUID();
    String name = "A".repeat(101);

    assertThrows(IllegalArgumentException.class, () -> new Category(id, name));
  }

  @Test
  void shouldPreserveNameWhenRenameIsInvalid() {
    Category category = new Category(UUID.randomUUID(), "Electronics");

    assertThrows(IllegalArgumentException.class, () -> category.rename("A"));

    assertEquals("Electronics", category.getName());
  }
}
