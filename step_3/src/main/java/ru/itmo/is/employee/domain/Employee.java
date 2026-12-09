package ru.itmo.is.employee.domain;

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
import ru.itmo.is.common.db.EmployeePositionDb;

import java.time.LocalDateTime;

/** Сотрудник (таблица {@code employee}). */
@Entity
@Table(name = "employee")
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "name", length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "position", columnDefinition = "employee_position_enum")
    private EmployeePositionDb position;

    @Column(name = "rentalspot")
    private Long rentalSpotId;

    @Column(name = "email", length = 150)
    private String email;

    @Column(name = "passwordhash", length = 255)
    private String passwordHash;

    @Column(name = "refreshtokenhash", length = 64)
    private String refreshTokenHash;

    @Column(name = "refreshtokenexpiresat")
    private LocalDateTime refreshTokenExpiresAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public EmployeePositionDb getPosition() {
        return position;
    }

    public void setPosition(EmployeePositionDb position) {
        this.position = position;
    }

    public Long getRentalSpotId() {
        return rentalSpotId;
    }

    public void setRentalSpotId(Long rentalSpotId) {
        this.rentalSpotId = rentalSpotId;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getRefreshTokenHash() {
        return refreshTokenHash;
    }

    public void setRefreshTokenHash(String refreshTokenHash) {
        this.refreshTokenHash = refreshTokenHash;
    }

    public LocalDateTime getRefreshTokenExpiresAt() {
        return refreshTokenExpiresAt;
    }

    public void setRefreshTokenExpiresAt(LocalDateTime refreshTokenExpiresAt) {
        this.refreshTokenExpiresAt = refreshTokenExpiresAt;
    }
}