package com.tcs.medverse.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public class AppointmentRescheduleRequest {

    @NotNull(message = "New appointment date is required")
    private LocalDate newDate;

    @NotBlank(message = "New time slot is required")
    private String newSlot;

    @NotBlank(message = "Reason is required")
    private String reason;

    public AppointmentRescheduleRequest() {
    }

    public LocalDate getNewDate() {
        return newDate;
    }

    public void setNewDate(LocalDate newDate) {
        this.newDate = newDate;
    }

    public String getNewSlot() {
        return newSlot;
    }

    public void setNewSlot(String newSlot) {
        this.newSlot = newSlot;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
