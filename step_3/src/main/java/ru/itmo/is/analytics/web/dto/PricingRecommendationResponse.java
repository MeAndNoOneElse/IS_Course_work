package ru.itmo.is.analytics.web.dto;

import java.math.BigDecimal;

/** Pricing recommendation (PLAYBOOK §19.6.2, FR-ANL-9). */
public record PricingRecommendationResponse(Long spotId, Long typeId, Float size,
                                            BigDecimal currentPrice,
                                            BigDecimal recommendedPrice,
                                            BigDecimal minPrice, BigDecimal maxPrice,
                                            String reason) {
}