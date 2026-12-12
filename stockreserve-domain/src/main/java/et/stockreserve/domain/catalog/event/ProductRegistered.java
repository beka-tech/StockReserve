package et.stockreserve.domain.catalog.event;

import et.stockreserve.domain.shared.event.DomainEvent;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record ProductRegistered(
    UUID eventId,
    UUID productId,
    String sku,
    Instant occurredAt) implements DomainEvent {

  public ProductRegistered {
    Objects.requireNonNull(eventId, "Event ID is required");
  }

  public ProductRegistered(UUID productId, String sku, Instant occurredAt) {
    this(UUID.randomUUID(), productId, sku, occurredAt);
  }
}
