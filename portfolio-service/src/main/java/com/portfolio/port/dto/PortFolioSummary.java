package com.portfolio.port.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PortFolioSummary {
    private double totalValue;
    private double gainLoss;
}
