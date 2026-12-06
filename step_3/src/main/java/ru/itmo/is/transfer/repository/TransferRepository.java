package ru.itmo.is.transfer.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ru.itmo.is.transfer.domain.Transfer;

import java.util.Collection;
import java.util.List;

public interface TransferRepository extends JpaRepository<Transfer, Long>,
        JpaSpecificationExecutor<Transfer> {

    List<Transfer> findAllByIdIn(Collection<Long> ids);

    boolean existsBySenderSpotIdOrRecipientSpotId(long senderSpotId, long recipientSpotId);
}