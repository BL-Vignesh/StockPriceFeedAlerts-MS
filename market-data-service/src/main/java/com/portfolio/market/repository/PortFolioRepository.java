package com.portfolio.market.repository;

import com.portfolio.market.entities.Portfolio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PortFolioRepository extends JpaRepository<Portfolio, Long> {
    List<Portfolio> findByStockSymbol(String symbol);
    List<Portfolio> findByUserId(Long userId);
}
