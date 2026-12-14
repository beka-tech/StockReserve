package et.stockreserve.domain.shared.validation;

public final class NameValidator {

  private NameValidator() {
  }

  public static String validate(
      String name,
      String field,
      int minLength,
      int maxLength) {

    // validate constraints

    if (minLength < 1 || maxLength < minLength) {
      throw new IllegalArgumentException("Invalid name length constraints");
    }

    // Validate null

    if (name == null || name.isBlank()) {
      throw new IllegalArgumentException(field + "cannot be null or blank ");
    }

    // Normalize

    String normalized = name.strip();

    // Count characters

    int lenght = normalized.codePointCount(0, normalized.length());

    // validate length

    if (lenght < minLength || lenght > maxLength) {

      throw new IllegalArgumentException(
          field + "must contain between "
              + minLength + "and "
              + maxLength + "characters");
    }
    // Return valid name
    return normalized;

  }
}