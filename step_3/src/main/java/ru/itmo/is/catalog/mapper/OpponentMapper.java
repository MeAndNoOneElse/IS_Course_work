package ru.itmo.is.catalog.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.is.catalog.domain.Opponent;
import ru.itmo.is.catalog.domain.OpponentPrice;
import ru.itmo.is.catalog.web.dto.OpponentPriceResponse;
import ru.itmo.is.catalog.web.dto.OpponentResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Opponent mapper (PLAYBOOK §19.4). */
@Component
public class OpponentMapper {

    public OpponentResponse toResponse(Opponent opponent) {
        return new OpponentResponse(opponent.getId(), opponent.getOrgName(), opponent.getAddress());
    }

    public OpponentPriceResponse toPriceResponse(OpponentPrice price) {
        BigDecimal amount = price.getAmount() == null
                ? null
                : BigDecimal.valueOf(price.getAmount()).setScale(2, RoundingMode.HALF_UP);
        return new OpponentPriceResponse(
                price.getId(), price.getInventoryTypeId(), price.getSize(), amount);
    }
}