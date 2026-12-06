package com.inventoryapi.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "products")
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String sku;
    private String name;
    private String description;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Category category;
    private BigDecimal costPrice;
    private BigDecimal salePrice;
    private int quantity;
    private int minimumQuantity;
    private boolean active;
    private Instant createdAt;
    private Instant updatedAt;

    protected Product() {}

    public Product(Instant now) {
        active = true;
        createdAt = now;
        updatedAt = now;
    }

    public void update(String sku, String name, String description, Category category,
                       BigDecimal costPrice, BigDecimal salePrice, int minimumQuantity, Instant now) {
        this.sku = sku;
        this.name = name;
        this.description = description;
        this.category = category;
        this.costPrice = costPrice;
        this.salePrice = salePrice;
        this.minimumQuantity = minimumQuantity;
        updatedAt = now;
    }

    public void changeBalance(int quantity, Instant now) {
        this.quantity = quantity;
        updatedAt = now;
    }

    public void deactivate(Instant now) {
        if (active) {
            active = false;
            updatedAt = now;
        }
    }

    public Long getId() { return id; }
    public String getSku() { return sku; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public Category getCategory() { return category; }
    public BigDecimal getCostPrice() { return costPrice; }
    public BigDecimal getSalePrice() { return salePrice; }
    public int getQuantity() { return quantity; }
    public int getMinimumQuantity() { return minimumQuantity; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
