package et.stockreserve.domain.catalog.model;

import et.stockreserve.domain.shared.validation.NameValidator;
import java.util.Objects;
import java.util.UUID;

public class Brand {

  private final UUID id;
  private String name;

  public Brand(UUID id, String name) {
    this.id = Objects.requireNonNull(id);
    this.name = NameValidator.validate(name, "Brand", 2, 100);
  }

  public void rename(String name) {
    this.name = NameValidator.validate(name, "Brand", 2, 100);
  }

  public UUID getId() {
    return id;
  }

  public String getName() {
    return name;
  }

}