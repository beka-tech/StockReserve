package et.stockreserve.domain.shared.valueobject;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;

public record Money(
    BigDecimal amount,
    Currency currency) implements Comparable<Money> {

  public Money {
    Objects.requireNonNull(amount, "Amount is required");
    Objects.requireNonNull(currency, "Currency is required");

    int scale = currency.getDefaultFractionDigits();

    if (scale < 0) {
      throw new IllegalArgumentException(
          "Unsupported currency precision");
    }

    amount = amount.setScale(
        scale,
        RoundingMode.UNNECESSARY);
  }

  // Factory methods

  public static Money of(String amount, String currency) {
    return new Money(
        new BigDecimal(amount),
        Currency.getInstance(currency));
  }

  public static Money zero(Currency currency) {
    return new Money(BigDecimal.ZERO, currency);
  }

  // Monetary operations

  public Money add(Money other) {
    requireSameCurrency(other);

    return new Money(
        amount.add(other.amount),
        currency);
  }

  public Money subtract(Money other) {
    requireSameCurrency(other);

    return new Money(
        amount.subtract(other.amount),
        currency);
  }

  public Money multiply(long quantity) {
    return new Money(
        amount.multiply(BigDecimal.valueOf(quantity)),
        currency);
  }

  // Business predicates

  public boolean isPositive() {
    return amount.signum() > 0;
  }

  public boolean isNegative() {
    return amount.signum() < 0;
  }

  public boolean isZero() {
    return amount.signum() == 0;
  }

  // Comparison

  @Override
  public int compareTo(Money other) {
    requireSameCurrency(other);

    return amount.compareTo(other.amount);
  }

  // Invariant enforcement

  private void requireSameCurrency(Money other) {
    Objects.requireNonNull(other);

    if (!currency.equals(other.currency)) {
      throw new IllegalArgumentException(
          "Currency mismatch");
    }
  }
}