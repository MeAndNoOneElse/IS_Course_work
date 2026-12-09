package ru.itmo.is.rent.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Type;
import org.hibernate.type.SqlTypes;
import ru.itmo.is.common.persistence.DurationIntervalUserType;
import ru.itmo.is.common.db.RentStateDb;

import java.time.Duration;
import java.time.LocalDateTime;

/** Аренда (таблица {@code rent}). */
@Entity
@Table(name = "rent")
public class Rent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "clientid", nullable = false)
    private Long clientId;

    @Column(name = "inventoryid")
    private Long inventoryId;

    @Column(name = "employeeid")
    private Long employeeId;

    @Column(name = "spotid", nullable = false)
    private Long spotId;

    @Type(DurationIntervalUserType.class)
    @Column(name = "duration", nullable = false, columnDefinition = "interval")
    private Duration duration;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "state", nullable = false, columnDefinition = "rent_state_enum")
    private RentStateDb state;

    @Column(name = "startat", nullable = false)
    private LocalDateTime startAt;

    /** fixes #16: фактическая сумма аренды (полная или пропорциональная); NULL — не закрыта. */
    @Column(name = "price")
    private Float price;

    /** fixes #16: момент фактического возврата; NULL — аренда не закрыта. */
    @Column(name = "completedat")
    private LocalDateTime completedAt;

    public Float getPrice() {
        return price;
    }

    public void setPrice(Float price) {
        this.price = price;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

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

    public Long getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }

    public Long getSpotId() {
        return spotId;
    }

    public void setSpotId(Long spotId) {
        this.spotId = spotId;
    }

    public Duration getDuration() {
        return duration;
    }

    public void setDuration(Duration duration) {
        this.duration = duration;
    }

    public RentStateDb getState() {
        return state;
    }

    public void setState(RentStateDb state) {
        this.state = state;
    }

    public LocalDateTime getStartAt() {
        return startAt;
    }

    public void setStartAt(LocalDateTime startAt) {
        this.startAt = startAt;
    }
}