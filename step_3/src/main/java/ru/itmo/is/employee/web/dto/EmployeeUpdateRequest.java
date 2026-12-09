package ru.itmo.is.employee.web.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import ru.itmo.is.common.api.EmployeePositionApi;

/**
 * Presence-aware DTO for PATCH /employees/{id} (PLAYBOOK §14.3, D-P1-04).
 *
 * <p>The presence flags distinguish an absent JSON property from an explicit
 * {@code null}; {@code spotId: null} clears the assignment, while null for
 * name/email/position is rejected by the service.
 */
public class EmployeeUpdateRequest {

    private String name;
    private boolean namePresent;

    private String email;
    private boolean emailPresent;

    private EmployeePositionApi position;
    private boolean positionPresent;

    private Long spotId;
    private boolean spotIdPresent;

    public String getName() {
        return name;
    }

    @JsonSetter("name")
    public void setName(String name) {
        this.name = name;
        this.namePresent = true;
    }

    public boolean isNamePresent() {
        return namePresent;
    }

    public String getEmail() {
        return email;
    }

    @JsonSetter("email")
    public void setEmail(String email) {
        this.email = email;
        this.emailPresent = true;
    }

    public boolean isEmailPresent() {
        return emailPresent;
    }

    public EmployeePositionApi getPosition() {
        return position;
    }

    @JsonSetter("position")
    public void setPosition(EmployeePositionApi position) {
        this.position = position;
        this.positionPresent = true;
    }

    public boolean isPositionPresent() {
        return positionPresent;
    }

    public Long getSpotId() {
        return spotId;
    }

    @JsonSetter("spotId")
    public void setSpotId(Long spotId) {
        this.spotId = spotId;
        this.spotIdPresent = true;
    }

    public boolean isSpotIdPresent() {
        return spotIdPresent;
    }

    public boolean isEmpty() {
        return !namePresent && !emailPresent && !positionPresent && !spotIdPresent;
    }
}