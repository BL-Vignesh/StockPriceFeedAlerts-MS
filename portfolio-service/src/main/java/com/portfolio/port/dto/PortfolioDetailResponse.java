package com.portfolio.port.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PortfolioDetailResponse {

    private Long userId;
    private double totalValue;
    private double totalInvested;
    private double totalGainLoss;
    private double totalGainLossPercent;
    private List<PortFolioItemSummary> stocks;
}
