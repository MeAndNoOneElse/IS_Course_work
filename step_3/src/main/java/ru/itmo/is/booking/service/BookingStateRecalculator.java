package ru.itmo.is.booking.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.booking.repository.BookingRepository;
import ru.itmo.is.common.db.InventoryStateDb;
import ru.itmo.is.inventory.domain.Inventory;
import ru.itmo.is.inventory.repository.InventoryRepository;

import java.util.Set;

/** Компенсация №1 (PLAYBOOK §6.3, FR-BKG-4). Вызывается только внутри транзакции BookingService.cancel. */
@Service
public class BookingStateRecalculator {

    private static final Set<InventoryStateDb> NON_RELEASABLE_STATES = Set.of(
            InventoryStateDb.rented,
            InventoryStateDb.needs_repair,
            InventoryStateDb.in_repair,
            InventoryStateDb.in_transfer,
            InventoryStateDb.written_off);

    private final InventoryRepository inventoryRepository;
    private final BookingRepository bookingRepository;

    public BookingStateRecalculator(InventoryRepository inventoryRepository,
                                    BookingRepository bookingRepository) {
        this.inventoryRepository = inventoryRepository;
        this.bookingRepository = bookingRepository;
    }

    @Transactional
    public void recalculate(long inventoryId) {
        Inventory inventory = inventoryRepository.findById(inventoryId).orElse(null);
        if (inventory == null) {
            return;
        }
        boolean hasFutureBookings = bookingRepository.existsFutureBooking(inventoryId);
        if (!hasFutureBookings && !NON_RELEASABLE_STATES.contains(inventory.getState())) {
            inventory.setState(InventoryStateDb.available);
        }
    }
}