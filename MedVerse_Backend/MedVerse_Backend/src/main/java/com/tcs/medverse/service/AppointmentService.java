package com.tcs.medverse.service;

import com.tcs.medverse.dto.*;
import com.tcs.medverse.entity.AccessNotification;
import com.tcs.medverse.entity.Appointment;
import com.tcs.medverse.entity.Doctor;
import com.tcs.medverse.entity.Signup;
import com.tcs.medverse.enums.Role;
import com.tcs.medverse.exception.BadRequestException;
import com.tcs.medverse.exception.ForbiddenException;
import com.tcs.medverse.exception.ResourceNotFoundException;
import com.tcs.medverse.repository.AccessNotificationRepository;
import com.tcs.medverse.repository.AppointmentRepository;
import com.tcs.medverse.repository.DoctorRepository;
import com.tcs.medverse.repository.PatientRepository;
import com.tcs.medverse.repository.SignupRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
@Service
public class AppointmentService {

    private static final List<String> STANDARD_SLOTS = List.of(
            "09:00 AM - 10:00 AM",
            "10:00 AM - 11:00 AM",
            "11:00 AM - 12:00 PM",
            "02:00 PM - 03:00 PM",
            "03:00 PM - 04:00 PM",
            "04:00 PM - 05:00 PM"
    );


    private LocalTime getSlotStartTime(String slot) {
        String startTimeStr = slot.split(" - ")[0].trim(); // ✅ trim added

        DateTimeFormatter formatter =
                DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH); // ✅ FIX

        return LocalTime.parse(startTimeStr, formatter);
    }

    private final AppointmentRepository appointmentRepository;
    private final SignupRepository signupRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final AccessNotificationRepository accessNotificationRepository;
    private final HealthcareSecurityService healthcareSecurityService;

    public AppointmentService(
            AppointmentRepository appointmentRepository,
            SignupRepository signupRepository,
            PatientRepository patientRepository,
            DoctorRepository doctorRepository,
            AccessNotificationRepository accessNotificationRepository,
            HealthcareSecurityService healthcareSecurityService) {
        this.appointmentRepository = appointmentRepository;
        this.signupRepository = signupRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.accessNotificationRepository = accessNotificationRepository;
        this.healthcareSecurityService = healthcareSecurityService;
    }

//    @Transactional(readOnly = true)
//    public List<Doctor> getDoctorsWithActiveAccess(Authentication authentication) {
//        Signup patientSignup = healthcareSecurityService.currentApprovedUser(authentication, Role.PATIENT);
//        String patientId = patientSignup.getUserId();
//
//        List<AccessNotification> activeSessions = accessNotificationRepository
//                .findByPatientIdAndAccessStatusOrderByNotifiedAtDesc(patientId, "APPROVED");
//
//        List<String> doctorIds = activeSessions.stream()
//                .filter(session -> session.getAccessEndedAt() == null)
//                .map(AccessNotification::getDoctorId)
//                .distinct()
//                .toList();
//
//        return doctorRepository.findAllById(doctorIds).stream()
//                .map(doc -> {
//                    signupRepository.findByUserId(doc.getDoctorId())
//                            .ifPresent(s -> doc.setFullName(s.getName()));
//                    return doc;
//                })
//                .toList();
//    }


    @Transactional(readOnly = true)
    public List<Doctor> getDoctorsWithActiveAccess() {

        return doctorRepository.findAll().stream()
                .map(doc -> {
                    signupRepository.findByUserId(doc.getDoctorId())
                            .ifPresent(s -> doc.setFullName(s.getName()));
                    return doc;
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SlotDto> getSlots(Authentication authentication, String doctorId, LocalDate date) {

        Signup currentUser = healthcareSecurityService.currentUser(authentication);

        List<Appointment> appointments = appointmentRepository
                .findByDoctorIdAndAppointmentDateAndStatusIn(
                        doctorId,
                        date,
                        List.of("PENDING", "CONFIRMED", "RESCHEDULED")
                );

        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();

        // ✅ PATIENT FLOW
        if (currentUser.getRole() == Role.PATIENT) {

            String patientId = currentUser.getUserId();

            Optional<Appointment> patientAppOpt = appointments.stream()
                    .filter(app -> app.getPatientId().equals(patientId))
                    .findFirst();

            if (patientAppOpt.isPresent()) {

                Appointment patientApp = patientAppOpt.get();

                return STANDARD_SLOTS.stream()
                        .map(slot -> {

                            SlotDto dto = new SlotDto();
                            dto.setTimeSlot(slot);

                            // ✅ NEW FIX: Block past slots
                            boolean isPastSlot = date.equals(today)
                                    && getSlotStartTime(slot).isBefore(now);

                            if (isPastSlot) {
                                dto.setStatus("UNAVAILABLE");
                            }
                            else if (slot.equals(patientApp.getTimeSlot())) {
                                dto.setStatus("BOOKED");
                                dto.setAppointmentId(patientApp.getAppointmentId());
                                dto.setPatientId(patientApp.getPatientId());
                                dto.setPatientName(patientApp.getPatientName());
                            }
                            else {
                                dto.setStatus("BLOCKED");
                            }

                            return dto;
                        })
                        .toList();
            }
        }

        // ✅ GENERAL FLOW
        return STANDARD_SLOTS.stream()
                .map(slot -> {

                    // ✅ NEW FIX: Block past slots
                    boolean isPastSlot = date.equals(today)
                            && getSlotStartTime(slot).isBefore(now);

                    if (isPastSlot) {
                        return new SlotDto(slot, "UNAVAILABLE");
                    }

                    Optional<Appointment> slotAppOpt = appointments.stream()
                            .filter(app -> app.getTimeSlot().equals(slot))
                            .findFirst();

                    if (slotAppOpt.isPresent()) {

                        Appointment slotApp = slotAppOpt.get();

                        SlotDto dto = new SlotDto();
                        dto.setTimeSlot(slot);
                        dto.setStatus("BOOKED");
                        dto.setAppointmentId(slotApp.getAppointmentId());
                        dto.setPatientId(slotApp.getPatientId());
                        dto.setPatientName(slotApp.getPatientName());

                        return dto;
                    } else {
                        return new SlotDto(slot, "AVAILABLE");
                    }
                })
                .toList();
    }

//    @Transactional(readOnly = true)
//    public List<SlotDto> getSlots(Authentication authentication, String doctorId, LocalDate date) {
//        Signup currentUser = healthcareSecurityService.currentUser(authentication);
//        List<Appointment> appointments = appointmentRepository
//                .findByDoctorIdAndAppointmentDateAndStatusIn(
//                        doctorId,
//                        date,
//                        List.of("PENDING", "CONFIRMED", "RESCHEDULED")
//                );
//
//        if (currentUser.getRole() == Role.PATIENT) {
//            String patientId = currentUser.getUserId();
//            Optional<Appointment> patientAppOpt = appointments.stream()
//                    .filter(app -> app.getPatientId().equals(patientId))
//                    .findFirst();
//
//            if (patientAppOpt.isPresent()) {
//                Appointment patientApp = patientAppOpt.get();
//                return STANDARD_SLOTS.stream()
//                        .map(slot -> {
//                            SlotDto dto = new SlotDto();
//                            dto.setTimeSlot(slot);
//                            if (slot.equals(patientApp.getTimeSlot())) {
//                                dto.setStatus("BOOKED");
//                                dto.setAppointmentId(patientApp.getAppointmentId());
//                                dto.setPatientId(patientApp.getPatientId());
//                                dto.setPatientName(patientApp.getPatientName());
//                            } else {
//                                dto.setStatus("BLOCKED");
//                            }
//                            return dto;
//                        })
//                        .toList();
//            }
//        }
//
//        return STANDARD_SLOTS.stream()
//                .map(slot -> {
//                    Optional<Appointment> slotAppOpt = appointments.stream()
//                            .filter(app -> app.getTimeSlot().equals(slot))
//                            .findFirst();
//
//                    if (slotAppOpt.isPresent()) {
//                        Appointment slotApp = slotAppOpt.get();
//                        SlotDto dto = new SlotDto();
//                        dto.setTimeSlot(slot);
//                        dto.setStatus("BOOKED");
//                        dto.setAppointmentId(slotApp.getAppointmentId());
//                        dto.setPatientId(slotApp.getPatientId());
//                        dto.setPatientName(slotApp.getPatientName());
//                        return dto;
//                    } else {
//                        return new SlotDto(slot, "AVAILABLE");
//                    }
//                })
//                .toList();
//    }

    @Transactional
    public AppointmentResponse bookAppointment(Authentication authentication, AppointmentBookRequest request) {

        Signup patientSignup = healthcareSecurityService.currentApprovedUser(authentication, Role.PATIENT);
        String patientId = patientSignup.getUserId();

        Doctor doctor = doctorRepository.findById(request.getDoctorId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Doctor not found with ID: " + request.getDoctorId()));

        Signup doctorSignup = signupRepository.findByUserId(doctor.getDoctorId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Doctor user info not found"));

        // ✅ Validate slot
        if (request.getTimeSlot() == null || !STANDARD_SLOTS.contains(request.getTimeSlot())) {
            throw new BadRequestException("Invalid or missing time slot");
        }

        // ✅ ✅ NEW FIX: Check patient across ALL doctors
        List<Appointment> patientAppointments = appointmentRepository
                .findByPatientIdAndAppointmentDateAndStatusIn(
                        patientId,
                        request.getAppointmentDate(),
                        List.of("PENDING", "CONFIRMED", "RESCHEDULED")
                );

        boolean sameSlotBookedElsewhere = patientAppointments.stream()
                .anyMatch(app -> app.getTimeSlot().equals(request.getTimeSlot()));

        if (sameSlotBookedElsewhere) {
            throw new BadRequestException(
                    "You already have an appointment at this time with another doctor."
            );
        }

        if (request.getAppointmentDate().equals(LocalDate.now())) {
            LocalTime now = LocalTime.now();
            LocalTime slotStart = getSlotStartTime(request.getTimeSlot());

            if (slotStart.isBefore(now)) {
                throw new BadRequestException("Cannot book past time slot");
            }
        }

        // ✅ Check doctor's appointments
        List<Appointment> existingActive = appointmentRepository
                .findByDoctorIdAndAppointmentDateAndStatusIn(
                        request.getDoctorId(),
                        request.getAppointmentDate(),
                        List.of("PENDING", "CONFIRMED", "RESCHEDULED")
                );

        // ✅ Prevent slot clash for doctor
        boolean slotTaken = existingActive.stream()
                .anyMatch(app -> app.getTimeSlot().equals(request.getTimeSlot()));

        if (slotTaken) {
            throw new BadRequestException("This time slot is already booked.");
        }

        // ✅ Create appointment
        Appointment appointment = new Appointment();

        appointment.setAppointmentId(
                UUID.randomUUID().toString().replace("-", "").substring(0, 32)
        );

        appointment.setPatientId(patientId);
        appointment.setPatientName(patientSignup.getName());

        appointment.setDoctorId(request.getDoctorId());
        appointment.setDoctorName(doctorSignup.getName());

        appointment.setAppointmentDate(request.getAppointmentDate());
        appointment.setTimeSlot(request.getTimeSlot());

        appointment.setStatus("PENDING");
        appointment.setCreatedAt(LocalDateTime.now());

        Appointment savedAppointment = appointmentRepository.save(appointment);

        AppointmentResponse response = new AppointmentResponse();
        response.setAppointmentId(savedAppointment.getAppointmentId());
        response.setDoctorId(savedAppointment.getDoctorId());
        response.setDoctorName(savedAppointment.getDoctorName());
        response.setAppointmentDate(savedAppointment.getAppointmentDate());
        response.setTimeSlot(savedAppointment.getTimeSlot());
        response.setStatus(savedAppointment.getStatus());

        return response;
    }

//    @Transactional
//    public AppointmentResponse bookAppointment(Authentication authentication, AppointmentBookRequest request) {
//        Signup patientSignup = healthcareSecurityService.currentApprovedUser(authentication, Role.PATIENT);
//        String patientId = patientSignup.getUserId();
//
//        Doctor doctor = doctorRepository.findById(request.getDoctorId())
//                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with ID: " + request.getDoctorId()));
//
//        Signup doctorSignup = signupRepository.findByUserId(doctor.getDoctorId())
//                .orElseThrow(() -> new ResourceNotFoundException("Doctor user info not found"));
//
//        Optional<AccessNotification> accessOpt = accessNotificationRepository
//                .findFirstByPatientIdAndDoctorIdAndAccessStatusAndAccessEndedAtIsNull(
//                        patientId,
//                        request.getDoctorId(),
//                        "APPROVED"
//                );
//        if (accessOpt.isEmpty()) {
//            throw new BadRequestException("You can only book appointments with doctors who have active approved access to your profile.");
//        }
//
//        List<Appointment> existingActive = appointmentRepository
//                .findByDoctorIdAndAppointmentDateAndStatusIn(
//                        request.getDoctorId(),
//                        request.getAppointmentDate(),
//                        List.of("PENDING", "CONFIRMED", "RESCHEDULED")
//                );
//
//        List<Appointment> patientActive = existingActive.stream()
//                .filter(app -> app.getPatientId().equals(patientId))
//                .toList();
//
//        if (!patientActive.isEmpty()) {
//            throw new BadRequestException("You already have an appointment booked with this doctor on this day. You cannot book multiple slots.");
//        }
//
//        List<Appointment> slotActive = existingActive.stream()
//                .filter(app -> app.getTimeSlot().equals(request.getTimeSlot()))
//                .toList();
//
//        if (!slotActive.isEmpty()) {
//            throw new BadRequestException("This time slot is already booked by another patient.");
//        }
//
//        if (!STANDARD_SLOTS.contains(request.getTimeSlot())) {
//            throw new BadRequestException("Invalid time slot selected.");
//        }
//
//        Appointment appointment = new Appointment();
//        appointment.setAppointmentId(UUID.randomUUID().toString().replace("-", "").substring(0, 32));
//        appointment.setPatientId(patientId);
//        appointment.setPatientName(patientSignup.getName());
//        appointment.setDoctorId(request.getDoctorId());
//        appointment.setDoctorName(doctorSignup.getName());
//        appointment.setAppointmentDate(request.getAppointmentDate());
//        appointment.setTimeSlot(request.getTimeSlot());
//        appointment.setStatus("PENDING");
//        appointment.setCreatedAt(LocalDateTime.now());
//
//        Appointment saved = appointmentRepository.save(appointment);
//        return mapToResponse(saved);
//    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> getPatientAppointments(Authentication authentication) {
        Signup patientSignup = healthcareSecurityService.currentApprovedUser(authentication, Role.PATIENT);
        return appointmentRepository.findByPatientIdOrderByAppointmentDateDesc(patientSignup.getUserId())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> getDoctorAppointments(Authentication authentication) {
        Signup doctorSignup = healthcareSecurityService.currentApprovedUser(authentication, Role.DOCTOR);
        return appointmentRepository.findByDoctorIdOrderByAppointmentDateDesc(doctorSignup.getUserId())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional
    public AppointmentResponse updateStatus(Authentication authentication, String appointmentId, AppointmentStatusUpdateRequest request) {
        Signup doctorSignup = healthcareSecurityService.currentApprovedUser(authentication, Role.DOCTOR);
        String doctorId = doctorSignup.getUserId();

        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with ID: " + appointmentId));

        if (!appointment.getDoctorId().equals(doctorId)) {
            throw new ForbiddenException("You are not authorized to update status for this appointment");
        }

        String newStatus = request.getStatus().toUpperCase();
        if (!List.of("CONFIRMED", "REJECTED", "COMPLETED").contains(newStatus)) {
            throw new BadRequestException("Invalid status update. Only CONFIRMED, REJECTED or COMPLETED are allowed.");
        }

        appointment.setStatus(newStatus);
        if ("REJECTED".equals(newStatus) && request.getReason() != null) {
            appointment.setRescheduleReason(request.getReason());
        }

        Appointment saved = appointmentRepository.save(appointment);
        return mapToResponse(saved);
    }

    @Transactional
    public AppointmentResponse submitFeedback(
            Authentication authentication,
            String appointmentId,
            AppointmentFeedbackRequest request) {

        Signup patientSignup = healthcareSecurityService.currentApprovedUser(authentication, Role.PATIENT);
        String patientId = patientSignup.getUserId();

        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with ID: " + appointmentId));

        if (!appointment.getPatientId().equals(patientId)) {
            throw new ForbiddenException("You are not authorized to submit feedback for this appointment");
        }

        if (!"COMPLETED".equalsIgnoreCase(appointment.getStatus())) {
            throw new BadRequestException("Feedback can only be submitted for completed appointments");
        }

        if (appointment.getRating() != null) {
            throw new BadRequestException("Feedback has already been submitted for this appointment");
        }

        appointment.setRating(request.getRating());
        appointment.setFeedbackTitle(request.getFeedbackTitle());
        appointment.setFeedbackDescription(request.getFeedbackDescription());

        Appointment saved = appointmentRepository.save(appointment);
        return mapToResponse(saved);
    }

    @Transactional
    public AppointmentResponse reschedule(Authentication authentication, String appointmentId, AppointmentRescheduleRequest request) {
        Signup doctorSignup = healthcareSecurityService.currentApprovedUser(authentication, Role.DOCTOR);
        String doctorId = doctorSignup.getUserId();

        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with ID: " + appointmentId));

        if (!appointment.getDoctorId().equals(doctorId)) {
            throw new ForbiddenException("You are not authorized to reschedule this appointment");
        }

        if (request.getNewDate().isBefore(appointment.getAppointmentDate())) {
            throw new BadRequestException("The rescheduled date cannot be before the original appointment date (" + appointment.getAppointmentDate() + ").");
        }

        List<Appointment> existingActive = appointmentRepository
                .findByDoctorIdAndAppointmentDateAndStatusIn(
                        doctorId,
                        request.getNewDate(),
                        List.of("PENDING", "CONFIRMED", "RESCHEDULED")
                );

        List<Appointment> slotActive = existingActive.stream()
                .filter(app -> !app.getAppointmentId().equals(appointmentId))
                .filter(app -> app.getTimeSlot().equals(request.getNewSlot()))
                .toList();

        if (!slotActive.isEmpty()) {
            throw new BadRequestException("The target slot is already booked by another patient on this day.");
        }

        String patientIdOfApp = appointment.getPatientId();
        List<Appointment> patientActive = existingActive.stream()
                .filter(app -> !app.getAppointmentId().equals(appointmentId))
                .filter(app -> app.getPatientId().equals(patientIdOfApp))
                .toList();

        if (!patientActive.isEmpty()) {
            throw new BadRequestException("The patient already has another appointment booked with you on this day.");
        }

        if (!STANDARD_SLOTS.contains(request.getNewSlot())) {
            throw new BadRequestException("Invalid time slot selected.");
        }

        appointment.setAppointmentDate(request.getNewDate());
        appointment.setTimeSlot(request.getNewSlot());
        appointment.setStatus("RESCHEDULED");
        appointment.setRescheduleReason(request.getReason());

        Appointment saved = appointmentRepository.save(appointment);
        return mapToResponse(saved);
    }

    private AppointmentResponse mapToResponse(Appointment entity) {
        AppointmentResponse response = new AppointmentResponse();
        response.setAppointmentId(entity.getAppointmentId());
        response.setPatientId(entity.getPatientId());
        response.setPatientName(entity.getPatientName());
        response.setDoctorId(entity.getDoctorId());
        response.setDoctorName(entity.getDoctorName());
        response.setAppointmentDate(entity.getAppointmentDate());
        response.setTimeSlot(entity.getTimeSlot());
        response.setStatus(entity.getStatus());
        response.setRescheduleReason(entity.getRescheduleReason());
        response.setRating(entity.getRating());
        response.setFeedbackTitle(entity.getFeedbackTitle());
        response.setFeedbackDescription(entity.getFeedbackDescription());
        response.setCreatedAt(entity.getCreatedAt());
        return response;
    }
}
