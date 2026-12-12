package com.fixforward.bookingjob.repairjob;

import java.math.BigDecimal;

public record CompletionPartResponse(String partName, int quantity, BigDecimal unitCost) {
    static CompletionPartResponse from(CompletionPart part) {
        return new CompletionPartResponse(part.getPartName(), part.getQuantity(), part.getUnitCost());
    }
}
