# The catalog domain

The catalog defines a product's identity, price, category, brand, and status. Start with `et.stockreserve.domain.catalog.model.Product`. It is the **aggregate root**, the object you call when you want to change a product. Its methods enforce the rules for that change and collect any resulting domain events. [Product source][product]

## Follow one product

This example registers a notebook, activates it, changes its price, and deactivates it. The second call to `changePrice` shows what happens when the requested price already matches the current price.

```java
import et.stockreserve.domain.catalog.model.Brand;
import et.stockreserve.domain.catalog.model.Category;
import et.stockreserve.domain.catalog.model.Product;
import et.stockreserve.domain.catalog.valueobject.ProductName;
import et.stockreserve.domain.catalog.valueobject.Sku;
import et.stockreserve.domain.shared.valueobject.Money;
import java.util.UUID;

class CatalogExample {
    public static void main(String[] args) {
        var category = new Category(UUID.randomUUID(), "Stationery");
        var brand = new Brand(UUID.randomUUID(), "Paperworks");
        var product = Product.register(
            UUID.randomUUID(), new Sku(" nb-001 "), ProductName.of("Notebook"),
            Money.of("100.00", "ETB"), category.getId(), brand.getId(), null);

        product.activate();
        product.changePrice(Money.of("125.00", "ETB"));
        product.changePrice(Money.of("125", "ETB"));
        product.deactivate();

        var events = product.pullDomainEvents();
        for (var event : events) {
            System.out.println(event.getClass().getSimpleName());
        }
    }
}
```

The example prints four lines. Both spellings of 125 birr produce equal `Money` values, so only the first price change creates an event.

```text
ProductRegistered
ProductActivated
ProductPriceChanged
ProductDeactivated
```

## Product operations

The caller supplies the product UUID and SKU at registration. Both stay with the product throughout its life. The product holds category and brand UUIDs, so renaming a category or brand preserves that reference. [Product][product] · [Category][category] · [Brand][brand]

| Call | Behavior | Event recorded |
| --- | --- | --- |
| `Product.register(...)` | Creates a product in `DRAFT`. | `ProductRegistered` with the normalized SKU |
| `activate()` | Moves `DRAFT` or `INACTIVE` to `ACTIVE`. Calling it on an active product returns immediately. | `ProductActivated` on transition |
| `deactivate()` | Moves `ACTIVE` to `INACTIVE`. Calling it in either other state throws `IllegalStateException`. | `ProductDeactivated` on transition |
| `changePrice(price)` | Accepts a nonnegative price in any status. Compares both amount and currency. | `ProductPriceChanged` with `oldPrice` and `newPrice` when the price differs |
| `rename(name)`, `changeCategory(id)`, `changeBrand(id)`, `changeDescription(text)` | Updates the corresponding field in any status. | None |

## Reading domain events

A **domain event** is a record of something that already happened. In the example, `changePrice(...)` requests a change. The resulting `ProductPriceChanged` records which product changed and its price before and after the call.

Every catalog event carries three values. The `productId` identifies the product. The `eventId` identifies that single occurrence. Two price changes on the same notebook share a product ID and have different event IDs. The `occurredAt` timestamp is the `Instant` when the product recorded the change. [Catalog event records][events]

The shared `DomainEvent` interface requires `eventId()` and `occurredAt()`. Java creates these methods from the record components `UUID eventId` and `Instant occurredAt`. The constructor used by `Product` generates the event ID once, so later reads return the same UUID. [DomainEvent][domain-event] · [ProductRegistered][registered]

`pullDomainEvents()` returns an unmodifiable list in the order the events were recorded and clears the product's pending list. A second pull is empty until another operation records an event. The list lives in memory. A caller that needs to save or publish those events must handle the returned list. [AggregateRoot][aggregate]

## Input rules and exceptions

| Input | Rule and example |
| --- | --- |
| SKU | `Sku` strips surrounding whitespace, converts to uppercase, and requires 3–50 characters from `A–Z`, `0–9`, and `-`. The example stores `NB-001`. An invalid value such as `NB 001` throws `InvalidSkuException`. |
| Product name | `ProductName` strips surrounding whitespace and requires a nonblank value of 2–200 Unicode code points. Invalid input throws `InvalidProductException`. |
| Price | `Money` stores an amount and currency using the currency's decimal precision. For ETB, `"125"` becomes `125.00`, and `"125.001"` throws `ArithmeticException` because rounding would be required. A zero product price is valid. A negative product price throws `IllegalArgumentException`. |
| Category and brand | Their constructors and `rename` methods strip surrounding whitespace and throw `IllegalArgumentException` for a null or blank name. `Product` requires both reference IDs. `Category` also requires its own ID. The standalone `Brand` constructor currently accepts a null ID. |
| Required and optional values | Registration requires a product ID, SKU, name, price, category ID, and brand ID. Passing `null` for any of these arguments throws `NullPointerException`. The description is optional and can be cleared with `changeDescription(null)`. |

The exception package also defines `InactiveProductException`, which carries a product ID. The current `deactivate()` method throws `IllegalStateException` for an invalid transition. [SKU rules][sku] · [Product name rules][name] · [Money][money] · [Category and brand name rules][validator] · [Catalog exceptions][exceptions]

[product]: ../stockreserve-domain/src/main/java/et/stockreserve/domain/catalog/model/Product.java
[category]: ../stockreserve-domain/src/main/java/et/stockreserve/domain/catalog/model/Category.java
[brand]: ../stockreserve-domain/src/main/java/et/stockreserve/domain/catalog/model/Brand.java
[events]: ../stockreserve-domain/src/main/java/et/stockreserve/domain/catalog/event
[registered]: ../stockreserve-domain/src/main/java/et/stockreserve/domain/catalog/event/ProductRegistered.java
[domain-event]: ../stockreserve-domain/src/main/java/et/stockreserve/domain/shared/event/DomainEvent.java
[aggregate]: ../stockreserve-domain/src/main/java/et/stockreserve/domain/shared/model/AggregateRoot.java
[sku]: ../stockreserve-domain/src/main/java/et/stockreserve/domain/catalog/valueobject/Sku.java
[name]: ../stockreserve-domain/src/main/java/et/stockreserve/domain/catalog/valueobject/ProductName.java
[money]: ../stockreserve-domain/src/main/java/et/stockreserve/domain/shared/valueobject/Money.java
[validator]: ../stockreserve-domain/src/main/java/et/stockreserve/domain/shared/validation/NameValidator.java
[exceptions]: ../stockreserve-domain/src/main/java/et/stockreserve/domain/catalog/exception
