package com.tcs.medverse.controller;

import com.tcs.medverse.dto.*;
import com.tcs.medverse.entity.Doctor;
import com.tcs.medverse.service.AppointmentService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/appointments")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

//    @GetMapping("/patient/doctors")
//    public ResponseEntity<ApiResponse<List<Doctor>>> getDoctorsWithActiveAccess(
//            Authentication authentication) {
//        List<Doctor> list = appointmentService.getDoctorsWithActiveAccess(authentication);
//        return ResponseEntity.ok(ApiResponse.success("Doctors fetched successfully", list));
//    }

    @GetMapping("/patient/doctors")
    public ResponseEntity<ApiResponse<List<Doctor>>> getAllDoctors() {
        List<Doctor> list = appointmentService.getDoctorsWithActiveAccess();
        return ResponseEntity.ok(ApiResponse.success("Doctors fetched successfully", list));
    }

    @GetMapping("/slots")
    public ResponseEntity<ApiResponse<List<SlotDto>>> getSlots(
            Authentication authentication,
            @RequestParam String doctorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        List<SlotDto> list = appointmentService.getSlots(authentication, doctorId, date);
        return ResponseEntity.ok(ApiResponse.success("Slots fetched successfully", list));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AppointmentResponse>> bookAppointment(
            Authentication authentication,
            @Valid @RequestBody AppointmentBookRequest request) {
        AppointmentResponse response = appointmentService.bookAppointment(authentication, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Appointment booked successfully", response));
    }

    @GetMapping("/patient/me")
    public ResponseEntity<ApiResponse<List<AppointmentResponse>>> getPatientAppointments(
            Authentication authentication) {
        List<AppointmentResponse> list = appointmentService.getPatientAppointments(authentication);
        return ResponseEntity.ok(ApiResponse.success("Appointments fetched successfully", list));
    }

    @GetMapping("/doctor/me")
    public ResponseEntity<ApiResponse<List<AppointmentResponse>>> getDoctorAppointments(
            Authentication authentication) {
        List<AppointmentResponse> list = appointmentService.getDoctorAppointments(authentication);
        return ResponseEntity.ok(ApiResponse.success("Appointments fetched successfully", list));
    }

    @PutMapping("/{appointmentId}/status")
    public ResponseEntity<ApiResponse<AppointmentResponse>> updateStatus(
            Authentication authentication,
            @PathVariable String appointmentId,
            @Valid @RequestBody AppointmentStatusUpdateRequest request) {
        AppointmentResponse response = appointmentService.updateStatus(authentication, appointmentId, request);
        return ResponseEntity.ok(ApiResponse.success("Appointment status updated successfully", response));
    }

    @PutMapping("/{appointmentId}/feedback")
    public ResponseEntity<ApiResponse<AppointmentResponse>> submitFeedback(
            Authentication authentication,
            @PathVariable String appointmentId,
            @Valid @RequestBody AppointmentFeedbackRequest request) {
        AppointmentResponse response = appointmentService.submitFeedback(authentication, appointmentId, request);
        return ResponseEntity.ok(ApiResponse.success("Feedback submitted successfully", response));
    }

    @PutMapping("/{appointmentId}/reschedule")
    public ResponseEntity<ApiResponse<AppointmentResponse>> reschedule(
            Authentication authentication,
            @PathVariable String appointmentId,
            @Valid @RequestBody AppointmentRescheduleRequest request) {
        AppointmentResponse response = appointmentService.reschedule(authentication, appointmentId, request);
        return ResponseEntity.ok(ApiResponse.success("Appointment rescheduled successfully", response));
    }
}
