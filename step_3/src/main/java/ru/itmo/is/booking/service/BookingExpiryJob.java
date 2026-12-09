package ru.itmo.is.booking.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.inventory.repository.InventoryRepository;

/** Компенсация №2 (PLAYBOOK §6.3, §9/M5, C-08, D-18). */
@Service
public class BookingExpiryJob {

    private final InventoryRepository inventoryRepository;

    public BookingExpiryJob(InventoryRepository inventoryRepository) {
        this.inventoryRepository = inventoryRepository;
    }

    @Transactional
    @Scheduled(fixedDelayString = "${app.booking.expire-fixed-delay-ms:600000}",
               initialDelayString = "${app.booking.expire-initial-delay-ms:600000}")
    public void expireBooked() {
        inventoryRepository.releaseOrphanBooked();
    }
}