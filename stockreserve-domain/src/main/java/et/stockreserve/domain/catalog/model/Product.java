package et.stockreserve.domain.catalog.model;

import et.stockreserve.domain.catalog.valueobject.Sku;
import et.stockreserve.domain.catalog.valueobject.ProductName;

import et.stockreserve.domain.catalog.event.ProductRegistered;
import et.stockreserve.domain.catalog.exception.InvalidProductException;
import et.stockreserve.domain.catalog.event.ProductPriceChanged;
import et.stockreserve.domain.catalog.event.ProductActivated;
import et.stockreserve.domain.catalog.event.ProductDeactivated;

import et.stockreserve.domain.shared.model.AggregateRoot;
import et.stockreserve.domain.shared.valueobject.Money;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class Product extends AggregateRoot {

  private static final int MAX_DESCRIPTION_LENGTH = 2000;

  private final UUID id;
  private final Sku sku;

  private ProductName name;
  private Money price;

  private UUID categoryId;
  private UUID brandId;

  private String description;
  private ProductStatus status;

  // Constructor

  private Product(
      UUID id,
      Sku sku,
      ProductName name,
      Money price,
      UUID categoryId,
      UUID brandId,
      String description) {
    this.id = Objects.requireNonNull(id);
    this.sku = Objects.requireNonNull(sku);
    this.name = Objects.requireNonNull(name);
    this.price = validatePrice(price);
    this.categoryId = Objects.requireNonNull(categoryId);
    this.brandId = Objects.requireNonNull(brandId);
    // Validating only the constructor is insufficient because the description can
    // change later.
    this.description = validateDescription(description);
    this.status = ProductStatus.DRAFT;
  }

  // Factory Method

  public static Product register(
      UUID id,
      Sku sku,
      ProductName name,
      Money price,
      UUID categoryId,
      UUID brandId,
      String description) {
    Product product = new Product(
        id,
        sku,
        name,
        price,
        categoryId,
        brandId,
        description);

    product.registerEvent(
        new ProductRegistered(
            product.id,
            product.sku.value(),
            Instant.now()));

    return product;
  }

  // Business Behavior

  public void rename(ProductName name) {
    this.name = Objects.requireNonNull(name);
  }

  public void changePrice(Money newPrice) {

    newPrice = validatePrice(newPrice);

    ensureSameCurrency(newPrice);

    if (this.price.equals(newPrice)) {
      return;
    }

    Money oldPrice = this.price;

    this.price = newPrice;

    registerEvent(
        new ProductPriceChanged(
            id,
            oldPrice,
            newPrice,
            Instant.now()));
  }

  public void changeCategory(UUID categoryId) {
    this.categoryId = Objects.requireNonNull(categoryId);
  }

  public void changeBrand(UUID brandId) {
    this.brandId = Objects.requireNonNull(brandId);
  }

  public void changeDescription(String description) {
    this.description = validateDescription(description);
  }

  public void activate() {

    if (status == ProductStatus.ACTIVE) {
      return;
    }

    this.status = ProductStatus.ACTIVE;

    registerEvent(
        new ProductActivated(
            id,
            Instant.now()));
  }

  public void deactivate() {

    if (status != ProductStatus.ACTIVE) {
      throw new IllegalStateException(
          "Only active product can be deactivated");
    }

    this.status = ProductStatus.INACTIVE;

    registerEvent(
        new ProductDeactivated(
            id,
            Instant.now()));
  }

  public boolean isActive() {
    return status == ProductStatus.ACTIVE;
  }

  // Business Invariants

  private static Money validatePrice(Money price) {

    Objects.requireNonNull(price);

    if (price.amount().signum() < 0) {
      throw new IllegalArgumentException(
          "Product price cannot be negative");
    }

    return price;
  }

  // Read-Only Access

  public UUID getId() {
    return id;
  }

  public Sku getSku() {
    return sku;
  }

  public ProductName getName() {
    return name;
  }

  public Money getPrice() {
    return price;
  }

  public UUID getCategoryId() {
    return categoryId;
  }

  public UUID getBrandId() {
    return brandId;
  }

  public String getDescription() {
    return description;
  }

  public ProductStatus getStatus() {
    return status;
  }

  // Business-rule

  private void ensureSameCurrency(Money newPrice) {
    if (!this.price.currency().equals(newPrice.currency())) {
      throw new IllegalArgumentException("Product Price Currency cannot be changed ");
    }
  }

  private static String validateDescription(String description) {

    if (description == null) {
      return null;
    }

    String normalized = description.strip();

    if (normalized.isBlank()) {
      return null;
    }

    int length = normalized.codePointCount(0, normalized.length());

    if (length > MAX_DESCRIPTION_LENGTH) {
      throw new InvalidProductException("Description Cannot exceed " + MAX_DESCRIPTION_LENGTH + "Characters");
    }
    return normalized;
  }

}