package ru.itmo.is.booking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Бронь (таблица {@code booking}). Поля {@code status} нет — вычисляется. */
@Entity
@Table(name = "booking")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "clientid", nullable = false)
    private Long clientId;

    @Column(name = "inventoryid")
    private Long inventoryId;

    @Column(name = "bookingstart", nullable = false)
    private LocalDateTime bookingStart;

    @Column(name = "bookingend", nullable = false)
    private LocalDateTime bookingEnd;

    @Column(name = "bookingprice", nullable = false)
    private Float bookingPrice;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getClientId() {
        return clientId;
    }

    public void setClientId(Long clientId) {
        this.clientId = clientId;
    }

    public Long getInventoryId() {
        return inventoryId;
    }

    public void setInventoryId(Long inventoryId) {
        this.inventoryId = inventoryId;
    }

    public LocalDateTime getBookingStart() {
        return bookingStart;
    }

    public void setBookingStart(LocalDateTime bookingStart) {
        this.bookingStart = bookingStart;
    }

    public LocalDateTime getBookingEnd() {
        return bookingEnd;
    }

    public void setBookingEnd(LocalDateTime bookingEnd) {
        this.bookingEnd = bookingEnd;
    }

    public Float getBookingPrice() {
        return bookingPrice;
    }

    public void setBookingPrice(Float bookingPrice) {
        this.bookingPrice = bookingPrice;
    }
}