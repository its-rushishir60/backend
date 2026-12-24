package com.clienttrack.dashboard.dto;

import java.math.BigDecimal;

public record ClientTotal(Long id, String clientCode, String fullName, BigDecimal agreed, boolean archived,
                          BigDecimal received) {

    public BigDecimal remaining() {
        return agreed.subtract(received);
    }
}
