package et.stockreserve.domain.shared.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class NameValidatorTest {

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {" ", "\t\n"})
  void shouldRejectMissingOrBlankNames(String name) {
    assertThrows(IllegalArgumentException.class,
        () -> NameValidator.validate(name, "Name", 2, 5));
  }

  @Test
  void shouldStripSurroundingWhitespaceAndPreserveInternalSpaces() {
    assertEquals("A B", NameValidator.validate("\u2003A B\t", "Name", 2, 3));
  }

  @Test
  void shouldCountSupplementaryCharactersAsOneCodePoint() {
    String name = "A\uD83D\uDCD3";

    assertEquals(name, NameValidator.validate(name, "Name", 2, 2));
  }

  @ParameterizedTest
  @ValueSource(strings = {" A ", "ABCDEF"})
  void shouldRejectNamesOutsideTheLengthLimitsAfterStripping(String name) {
    assertThrows(IllegalArgumentException.class,
        () -> NameValidator.validate(name, "Name", 2, 5));
  }

  @ParameterizedTest
  @CsvSource({"0, 5", "3, 2"})
  void shouldRejectInvalidLengthLimits(int minLength, int maxLength) {
    assertThrows(IllegalArgumentException.class,
        () -> NameValidator.validate("AB", "Name", minLength, maxLength));
  }
}
