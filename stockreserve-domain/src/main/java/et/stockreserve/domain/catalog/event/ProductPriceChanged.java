package et.stockreserve.domain.catalog.event;

import et.stockreserve.domain.shared.event.DomainEvent;
import et.stockreserve.domain.shared.valueobject.Money;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record ProductPriceChanged(
    UUID eventId,
    UUID productId,
    Money oldPrice,
    Money newPrice,
    Instant occurredAt) implements DomainEvent {

  public ProductPriceChanged {
    Objects.requireNonNull(eventId, "Event ID is required");
  }

  public ProductPriceChanged(UUID productId, Money oldPrice, Money newPrice, Instant occurredAt) {
    this(UUID.randomUUID(), productId, oldPrice, newPrice, occurredAt);
  }
}
