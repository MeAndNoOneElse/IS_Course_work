package ru.itmo.is.transfer.web.dto;

import ru.itmo.is.common.api.TransferStatusApi;

import java.math.BigDecimal;
import java.util.List;

/** Ответ по перевозке (PLAYBOOK §8.4). */
public record TransferResponse(Long id, Long senderSpotId, String senderAddress,
                               Long recipientSpotId, String recipientAddress,
                               BigDecimal price, TransferStatusApi status,
                               List<TransferItemResponse> items) {
}