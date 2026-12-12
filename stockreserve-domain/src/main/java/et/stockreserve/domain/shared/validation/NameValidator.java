package et.stockreserve.domain.shared.validation;

public final class NameValidator {

  private NameValidator() {
  }

  public static String validate(String name, String field) {
    if (name == null || name.isBlank()) {
      throw new IllegalArgumentException(
          field + " name cannot be empty");
    }

    return name.strip();
  }
}