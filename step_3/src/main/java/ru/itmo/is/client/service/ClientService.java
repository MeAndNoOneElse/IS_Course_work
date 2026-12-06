package ru.itmo.is.client.service;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.client.mapper.ClientMapper;
import ru.itmo.is.client.repository.ClientHistoryRepository;
import ru.itmo.is.client.repository.ClientHistoryRow;
import ru.itmo.is.client.web.dto.ClientHistoryResponse;
import ru.itmo.is.client.web.dto.ClientResponse;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.web.PageResponse;
import ru.itmo.is.employee.domain.Client;
import ru.itmo.is.employee.repository.ClientRepository;

import java.math.BigDecimal;
import java.util.List;
import java.math.RoundingMode;

/** FR-CLI-1/2/3 (PLAYBOOK §19.3). */
@Service
public class ClientService {

    private final ClientRepository clientRepository;
    private final ClientHistoryRepository clientHistoryRepository;
    private final ClientMapper clientMapper;

    public ClientService(ClientRepository clientRepository,
                         ClientHistoryRepository clientHistoryRepository,
                         ClientMapper clientMapper) {
        this.clientRepository = clientRepository;
        this.clientHistoryRepository = clientHistoryRepository;
        this.clientMapper = clientMapper;
    }

    @Transactional(readOnly = true)
    public PageResponse<ClientResponse> list(String search, Pageable pageable) {
        List<ClientResponse> content;
        long total;
        if (search == null || search.isBlank()) {
            content = clientRepository.findAllPage(pageable).stream()
                    .map(clientMapper::toResponse)
                    .toList();
            total = clientRepository.count();
        } else {
            content = clientRepository.search(search, pageable).stream()
                    .map(clientMapper::toResponse)
                    .toList();
            total = clientRepository.countSearch(search);
        }
        int size = pageable.getPageSize();
        int totalPages = size == 0 ? 0 : (int) ((total + size - 1) / size);
        return new PageResponse<>(content, pageable.getPageNumber(), size, total, totalPages);
    }

    @Transactional(readOnly = true)
    public ClientResponse get(long id) {
        return clientRepository.findById(id)
                .map(clientMapper::toResponse)
                .orElseThrow(ClientService::notFound);
    }

    @Transactional(readOnly = true)
    public ClientHistoryResponse history(long clientId) {
        ClientHistoryRow row = clientHistoryRepository.history(clientId)
                .orElseThrow(ClientService::notFound);
        int overdueRents = intValue(row.getOverdueRents());
        int damagesCount = intValue(row.getDamagesCount());
        int reliabilityScore = Math.max(0,
                Math.min(100, 100 - 15 * overdueRents - 10 * damagesCount));

        return new ClientHistoryResponse(
                clientId,
                intValue(row.getRentsCount()),
                intValue(row.getCompletedRents()),
                overdueRents,
                damagesCount,
                money(row.getTotalSpent()),
                row.getLastRentAt(),
                reliabilityScore);
    }

    private static int intValue(Long value) {
        return value == null ? 0 : value.intValue();
    }

    private static BigDecimal money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private static ApiException notFound() {
        return new ApiException(ErrorCode.NOT_FOUND, "Клиент не найден");
    }
}