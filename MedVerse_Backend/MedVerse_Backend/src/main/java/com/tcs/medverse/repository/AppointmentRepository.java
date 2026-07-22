package com.tcs.medverse.repository;

import com.tcs.medverse.entity.Appointment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

@Repository
public interface AppointmentRepository extends JpaRepository<Appointment, String> {

    List<Appointment> findByPatientIdOrderByAppointmentDateDesc(String patientId);

    List<Appointment> findByDoctorIdOrderByAppointmentDateDesc(String doctorId);

    List<Appointment> findByDoctorIdAndAppointmentDate(String doctorId, LocalDate appointmentDate);

    List<Appointment> findByDoctorIdAndAppointmentDateAndStatusIn(String doctorId, LocalDate appointmentDate, Collection<String> statuses);

    List<Appointment> findByPatientIdAndAppointmentDateAndStatusIn(
            String patientId,
            LocalDate appointmentDate,
            List<String> statuses
    );
}