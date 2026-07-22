package com.tcs.medverse.dto;

public class SlotDto {

    private String timeSlot;
    private String status; // AVAILABLE, BOOKED, BLOCKED
    private String appointmentId;
    private String patientId;
    private String patientName;

    public SlotDto() {
    }

    public SlotDto(String timeSlot, String status) {
        this.timeSlot = timeSlot;
        this.status = status;
    }

    public String getTimeSlot() {
        return timeSlot;
    }

    public void setTimeSlot(String timeSlot) {
        this.timeSlot = timeSlot;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getAppointmentId() {
        return appointmentId;
    }

    public void setAppointmentId(String appointmentId) {
        this.appointmentId = appointmentId;
    }

    public String getPatientId() {
        return patientId;
    }

    public void setPatientId(String patientId) {
        this.patientId = patientId;
    }

    public String getPatientName() {
        return patientName;
    }

    public void setPatientName(String patientName) {
        this.patientName = patientName;
    }
}
