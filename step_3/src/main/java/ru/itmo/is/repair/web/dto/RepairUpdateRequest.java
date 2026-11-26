package ru.itmo.is.repair.web.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import ru.itmo.is.common.api.RequestStatusApi;

/** Presence-aware DTO для PATCH /repair-requests/{id} (PLAYBOOK §8.3, C-07). */
public class RepairUpdateRequest {

    private Long repairCenterId;
    private boolean repairCenterIdPresent;

    private Float price;
    private boolean pricePresent;

    private RequestStatusApi status;
    private boolean statusPresent;

    public Long getRepairCenterId() {
        return repairCenterId;
    }

    @JsonSetter("repairCenterId")
    public void setRepairCenterId(Long repairCenterId) {
        this.repairCenterId = repairCenterId;
        this.repairCenterIdPresent = true;
    }

    public boolean isRepairCenterIdPresent() {
        return repairCenterIdPresent;
    }

    public Float getPrice() {
        return price;
    }

    @JsonSetter("price")
    public void setPrice(Float price) {
        this.price = price;
        this.pricePresent = true;
    }

    public boolean isPricePresent() {
        return pricePresent;
    }

    public RequestStatusApi getStatus() {
        return status;
    }

    @JsonSetter("status")
    public void setStatus(RequestStatusApi status) {
        this.status = status;
        this.statusPresent = true;
    }

    public boolean isStatusPresent() {
        return statusPresent;
    }

    public boolean isEmpty() {
        return !repairCenterIdPresent && !pricePresent && !statusPresent;
    }
}