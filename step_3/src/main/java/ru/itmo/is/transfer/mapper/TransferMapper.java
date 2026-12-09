package ru.itmo.is.transfer.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.is.common.api.TransferStatusApi;
import ru.itmo.is.common.db.EnumBridge;
import ru.itmo.is.transfer.domain.Transfer;
import ru.itmo.is.transfer.web.dto.TransferItemResponse;
import ru.itmo.is.transfer.web.dto.TransferResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Маппер перевозки (PLAYBOOK §8.4, D-26). */
@Component
public class TransferMapper {

    public TransferResponse toResponse(Transfer transfer, String senderAddress,
                                       String recipientAddress, List<TransferItemResponse> items) {
        BigDecimal price = BigDecimal.valueOf(transfer.getPrice()).setScale(2, RoundingMode.HALF_UP);
        return new TransferResponse(
                transfer.getId(),
                transfer.getSenderSpotId(),
                senderAddress,
                transfer.getRecipientSpotId(),
                recipientAddress,
                price,
                EnumBridge.toApi(transfer.getStatus(), TransferStatusApi.class),
                items == null ? List.of() : items);
    }
}