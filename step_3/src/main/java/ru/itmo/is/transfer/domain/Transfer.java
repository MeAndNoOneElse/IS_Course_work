package ru.itmo.is.transfer.domain;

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
import ru.itmo.is.common.db.TransferStatusDb;

/** Перевозка (таблица {@code transfer}). Поля даты нет (REQ §8.2). */
@Entity
@Table(name = "transfer")
public class Transfer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "senderspotid", nullable = false)
    private Long senderSpotId;

    @Column(name = "recipientspotid", nullable = false)
    private Long recipientSpotId;

    @Column(name = "price", nullable = false)
    private Float price;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false, columnDefinition = "transfer_status_enum")
    private TransferStatusDb status;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getSenderSpotId() {
        return senderSpotId;
    }

    public void setSenderSpotId(Long senderSpotId) {
        this.senderSpotId = senderSpotId;
    }

    public Long getRecipientSpotId() {
        return recipientSpotId;
    }

    public void setRecipientSpotId(Long recipientSpotId) {
        this.recipientSpotId = recipientSpotId;
    }

    public Float getPrice() {
        return price;
    }

    public void setPrice(Float price) {
        this.price = price;
    }

    public TransferStatusDb getStatus() {
        return status;
    }

    public void setStatus(TransferStatusDb status) {
        this.status = status;
    }
}