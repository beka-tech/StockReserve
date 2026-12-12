package et.stockreserve.domain.shared.model;

import et.stockreserve.domain.shared.event.DomainEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public abstract class AggregateRoot {

  private final List<DomainEvent> domainEvents = new ArrayList<>();

  protected void registerEvent(DomainEvent event) {
    domainEvents.add(Objects.requireNonNull(event));
  }

  public List<DomainEvent> pullDomainEvents() {

    List<DomainEvent> events = List.copyOf(domainEvents);

    domainEvents.clear();

    return events;
  }
}