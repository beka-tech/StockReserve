package et.stockreserve.domain.catalog.event;

import et.stockreserve.domain.shared.event.DomainEvent;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record ProductDeactivated(
    UUID eventId,
    UUID productId,
    Instant occurredAt) implements DomainEvent {

  public ProductDeactivated {
    Objects.requireNonNull(eventId, "Event ID is required");
  }

  public ProductDeactivated(UUID productId, Instant occurredAt) {
    this(UUID.randomUUID(), productId, occurredAt);
  }
}
