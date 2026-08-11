package com.portfolio.alert.service;

import com.portfolio.alert.dto.response.ActiveThresholdResponse;
import com.portfolio.alert.dto.response.AlertHistoryResponse;
import com.portfolio.alert.entities.AlertHistory;
import com.portfolio.alert.entities.Portfolio;
import com.portfolio.alert.repository.AlertHistoryRepository;
import com.portfolio.alert.repository.PortFolioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AlertService {

    private final PortFolioRepository portFolioRepository;
    private final AlertHistoryRepository alertHistoryRepository;

    public List<ActiveThresholdResponse> getActiveThresholds(Long userId) {
        List<Portfolio> portfolios = portFolioRepository.findByUserId(userId);
        
        return portfolios.stream()
                .filter(p -> p.getUpperLimit() > 0 || p.getLowerLimit() > 0)
                .map(p -> new ActiveThresholdResponse(
                        p.getId(),
                        p.getStockSymbol(),
                        p.getBuyPrice(),
                        p.getUpperLimit(),
                        p.getLowerLimit(),
                        "ACTIVE"
                ))
                .collect(Collectors.toList());
    }

    public List<AlertHistoryResponse> getAlertHistory(Long userId) {
        List<AlertHistory> historyList = alertHistoryRepository.findByUserIdOrderByTimestampDesc(userId);
        
        return historyList.stream()
                .map(h -> new AlertHistoryResponse(
                        h.getId(),
                        h.getStockSymbol(),
                        h.getAlertType(),
                        h.getTriggeredPrice(),
                        h.getLimitCrossed(),
                        h.getMessage(),
                        h.getTimestamp(),
                        h.getStatus()
                ))
                .collect(Collectors.toList());
    }
}
