package com.inventoryapi.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "stock_movements")
public class StockMovement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Product product;
    @Enumerated(EnumType.STRING)
    private MovementType type;
    private int quantity;
    private int previousBalance;
    private int newBalance;
    private String note;
    private Instant occurredAt;

    protected StockMovement() {}

    public StockMovement(Product product, MovementType type, int quantity, int previousBalance,
                         int newBalance, String note, Instant occurredAt) {
        this.product = product;
        this.type = type;
        this.quantity = quantity;
        this.previousBalance = previousBalance;
        this.newBalance = newBalance;
        this.note = note;
        this.occurredAt = occurredAt;
    }

    public Long getId() { return id; }
    public Product getProduct() { return product; }
    public MovementType getType() { return type; }
    public int getQuantity() { return quantity; }
    public int getPreviousBalance() { return previousBalance; }
    public int getNewBalance() { return newBalance; }
    public String getNote() { return note; }
    public Instant getOccurredAt() { return occurredAt; }
}
