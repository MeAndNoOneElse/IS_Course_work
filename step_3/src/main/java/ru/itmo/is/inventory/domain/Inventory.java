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
import org.hibernate.type.SqlTypes;
import ru.itmo.is.common.db.InventoryConditionDb;
import ru.itmo.is.common.db.InventoryStateDb;

/** Единица инвентаря (таблица {@code inventory}). */
@Entity
@Table(name = "inventory")
public class Inventory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "type", nullable = false)
    private Long typeId;

    @Column(name = "size", nullable = false)
    private Float size;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "state", nullable = false, columnDefinition = "inventory_state_enum")
    private InventoryStateDb state;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "condition", columnDefinition = "inventory_condition_enum")
    private InventoryConditionDb condition;

    @Column(name = "bookingpercent", nullable = false)
    private Float bookingPercent;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTypeId() {
        return typeId;
    }

    public void setTypeId(Long typeId) {
        this.typeId = typeId;
    }

    public Float getSize() {
        return size;
    }

    public void setSize(Float size) {
        this.size = size;
    }

    public InventoryStateDb getState() {
        return state;
    }

    public void setState(InventoryStateDb state) {
        this.state = state;
    }

    public InventoryConditionDb getCondition() {
        return condition;
    }

    public void setCondition(InventoryConditionDb condition) {
        this.condition = condition;
    }

    public Float getBookingPercent() {
        return bookingPercent;
    }

    public void setBookingPercent(Float bookingPercent) {
        this.bookingPercent = bookingPercent;
    }
}