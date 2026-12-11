package com.fixforward.bookingjob.repairjob;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;

@Embeddable
public class CompletionPart {
    @Column(name = "part_name", nullable = false, length = 200)
    private String partName;
    @Column(name = "quantity", nullable = false)
    private int quantity;
    @Column(name = "unit_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitCost;

    protected CompletionPart() { }
    public CompletionPart(String partName, int quantity, BigDecimal unitCost) {
        this.partName = partName;
        this.quantity = quantity;
        this.unitCost = unitCost;
    }
    public String getPartName() { return partName; }
    public int getQuantity() { return quantity; }
    public BigDecimal getUnitCost() { return unitCost; }
}
