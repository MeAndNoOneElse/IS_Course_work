package ru.itmo.is.inventory.domain;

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
import ru.itmo.is.common.db.WriteOffReasonDb;

import java.time.Duration;
import java.time.LocalDate;

/** Списание (таблица {@code writeoff}). */
@Entity
@Table(name = "writeoff")
public class WriteOff {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "inventoryid")
    private Long inventoryId;

    @Type(DurationIntervalUserType.class)
    @Column(name = "exploitationduration", columnDefinition = "interval")
    private Duration exploitationDuration;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "reason", columnDefinition = "writeoff_reason_enum")
    private WriteOffReasonDb reason;

    @Column(name = "date", insertable = false, updatable = false)
    private LocalDate date;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getInventoryId() {
        return inventoryId;
    }

    public void setInventoryId(Long inventoryId) {
        this.inventoryId = inventoryId;
    }

    public Duration getExploitationDuration() {
        return exploitationDuration;
    }

    public void setExploitationDuration(Duration exploitationDuration) {
        this.exploitationDuration = exploitationDuration;
    }

    public WriteOffReasonDb getReason() {
        return reason;
    }

    public void setReason(WriteOffReasonDb reason) {
        this.reason = reason;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }
}