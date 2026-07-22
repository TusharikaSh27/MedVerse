import { CommonModule } from '@angular/common';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { Subscription } from 'rxjs';

import { Patient } from '../../../core/models/patient.model';
import { SidebarItem } from '../../../core/models/sidebar-item.model';
import { AppointmentService } from '../../../core/services/appointment.service';
import { PatientService } from '../../../core/services/patient.service';
import { AuthService } from '../../../core/services/auth.service';

import { EmptyStateComponent } from '../../../shared/components/empty-state/empty-state.component';
import { HealthcareFooterComponent } from '../../../shared/components/healthcare-footer/healthcare-footer.component';
import { LayoutSidebarComponent } from '../../../shared/components/layout-sidebar/layout-sidebar.component';
import { LogoutConfirmModalComponent } from '../../../shared/components/logout-confirm-modal/logout-confirm-modal.component';
import { PageHeaderComponent } from '../../../shared/components/page-header/page-header.component';
import { ToastMessageComponent } from '../../../shared/components/toast-message/toast-message.component';

interface DoctorInfo {
  doctorId: string;
  fullName?: string;
  designation?: string;
  department?: string;
  hospitalName?: string;
}

interface AppointmentDetails {
  appointmentId: string;
  patientId: string;
  patientName: string;
  doctorId: string;
  doctorName: string;
  appointmentDate: string;
  timeSlot: string;
  status: string;
  rescheduleReason?: string;
  rating?: number;
  feedbackTitle?: string;
  feedbackDescription?: string;
  createdAt: string;
}

interface SlotInfo {
  timeSlot: string;
  status: 'AVAILABLE' | 'BOOKED' | 'BLOCKED';
  appointmentId?: string;
  patientId?: string;
  patientName?: string;
}

@Component({
  selector: 'app-patient-appointments',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    RouterModule,
    LayoutSidebarComponent,
    LogoutConfirmModalComponent,
    PageHeaderComponent,
    ToastMessageComponent,
    EmptyStateComponent,
    HealthcareFooterComponent
  ],
  templateUrl: './patient-appointments.component.html',
  styleUrls: ['./patient-appointments.component.css']
})
export class PatientAppointmentsComponent implements OnInit, OnDestroy {
  private readonly photoStorageKey = 'medverse-patient-profile-photo';

  patient: Patient | null = null;
  patientPhoto = localStorage.getItem(this.photoStorageKey) || '';

  menuItems: SidebarItem[] = [
    { label: 'Dashboard', route: '/patient/home', icon: 'D', exact: true },
    { label: 'My Profile', route: '/patient/profile', icon: 'P', exact: true },
    { label: 'Emergency Details', route: '/patient/emergency-details', icon: 'E', exact: true },
    { label: 'My Medical Records', route: '/patient/medical-records', icon: 'M', exact: true },
    { label: 'Access Requests', route: '/patient/notifications', icon: 'N', badgeCount: 0, exact: true },
    { label: 'Appointments', route: '/patient/appointments', icon: 'A', exact: true },
    { label: 'Help & Support', route: '/patient/support', icon: 'H', exact: true }
  ];

  appointments: AppointmentDetails[] = [];
  authorizedDoctors: DoctorInfo[] = [];

  // Form selections
  selectedDoctorId = '';
  selectedDate = '';
  selectedSlot = '';
  slots: SlotInfo[] = [];

  todayStr = '';
  isLoading = true;
  isLoadingSlots = false;
  isSubmitting = false;

  showLogoutModal = false;
  showToast = false;
  toastMessage = '';
  toastType: 'success' | 'danger' | 'info' = 'info';

  // Feedback modal state
  showFeedbackModal = false;
  feedbackAppointmentId = '';
  feedbackRating = 0;
  feedbackTitle = '';
  feedbackDescription = '';
  hoveredRating = 0;

  private readonly subscriptions = new Subscription();

  constructor(
    private readonly appointmentService: AppointmentService,
    private readonly patientService: PatientService,
    private readonly authService: AuthService
  ) {
    const today = new Date();
    const yyyy = today.getFullYear();
    const mm = String(today.getMonth() + 1).padStart(2, '0');
    const dd = String(today.getDate()).padStart(2, '0');
    this.todayStr = `${yyyy}-${mm}-${dd}`;
  }


  
  

  ngOnInit(): void {
    this.subscriptions.add(
      this.patientService.getMyProfile().subscribe({
        next: response => {
          this.patient = this.unwrap(response);
        },
        error: error => {
          console.error('Unable to load patient profile:', error);
          this.patient = null;
        }
      })
    );

    this.refreshPatientPhoto();
    this.loadData();
  }

  ngOnDestroy(): void {
    this.subscriptions.unsubscribe();
  }

  loadData(): void {
    this.isLoading = true;
    this.subscriptions.add(
      this.appointmentService.getDoctorsWithActiveAccess().subscribe({
        next: res => {
          this.authorizedDoctors = res.data || [];
          this.loadAppointments();
        },
        error: err => {
          console.error('Failed to load authorized doctors:', err);
          this.isLoading = false;
          this.showToastMsg('Failed to load active doctors list.', 'danger');
        }
      })
    );
  }

  loadAppointments(): void {
    this.subscriptions.add(
      this.appointmentService.getPatientAppointments().subscribe({
        next: res => {
          this.appointments = res.data || [];
          this.isLoading = false;
        },
        error: err => {
          console.error('Failed to load patient appointments:', err);
          this.isLoading = false;
          this.showToastMsg('Failed to load appointments history.', 'danger');
        }
      })
    );
  }

  onDoctorOrDateChange(): void {
    this.selectedSlot = '';
    this.slots = [];
    if (!this.selectedDoctorId || !this.selectedDate) {
      return;
    }

    this.isLoadingSlots = true;
    this.appointmentService.getSlots(this.selectedDoctorId, this.selectedDate).subscribe({
      next: res => {
        this.slots = res.data || [];
        this.isLoadingSlots = false;
      },
      error: err => {
        console.error('Failed to load slots:', err);
        this.isLoadingSlots = false;
        this.showToastMsg('Failed to fetch available slots.', 'danger');
      }
    });
  }

  bookAppointment(): void {
    if (!this.selectedDoctorId || !this.selectedDate || !this.selectedSlot) {
      this.showToastMsg('Please choose doctor, date and available slot.', 'info');
      return;
    }

    this.isSubmitting = true;
    this.appointmentService.bookAppointment(this.selectedDoctorId, this.selectedDate, this.selectedSlot).subscribe({
      next: res => {
        this.showToastMsg('Appointment booked successfully!', 'success');
        this.selectedDoctorId = '';
        this.selectedDate = '';
        this.selectedSlot = '';
        this.slots = [];
        this.isSubmitting = false;
        this.loadAppointments();
      },
      // error: err => {
      //   console.error('Booking failed:', err);
      //   this.isSubmitting = false;
      //   const msg = err.error?.message || err.error?.data?.error || 'Failed to book appointment. Doctor might be booked already.';
      //   this.showToastMsg(msg, 'danger');
      // }
      error: (err) => {
      console.error('Booking failed:', err);
      this.isSubmitting = false;

      let msg = 'Failed to book appointment.';

      if (err?.error) {
        msg =
          err.error.message ||
          err.error.data?.error ||
          err.error.error ||
          msg;
      }

      this.showToastMsg(msg, 'danger');
  }
    });
  }

  getStatusClass(status: string): string {
    switch (status?.toUpperCase()) {
      case 'CONFIRMED':
        return 'status-confirmed';
      case 'PENDING':
        return 'status-pending';
      case 'REJECTED':
        return 'status-rejected';
      case 'RESCHEDULED':
        return 'status-rescheduled';
      default:
        return 'status-unknown';
    }
  }

  private unwrap(response: any): any {
    return response?.data || response;
  }

  private refreshPatientPhoto(): void {
    this.patientPhoto = localStorage.getItem(this.photoStorageKey) || '';
  }

  get patientAny(): any {
    return this.patient as any;
  }

  get patientBadgeText(): string {
    const id = this.patientAny?.patientId || this.patientAny?.userId || this.patientAny?.id || 'Patient';
    return `ID: ${id}`;
  }

  get patientAvatarText(): string {
    const name = this.patientAny?.fullName || this.patientAny?.name || this.patientAny?.patientName || this.patientAny?.email || 'Patient';
    return String(name)
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map(part => part.charAt(0).toUpperCase())
      .join('') || 'P';
  }

  get patientPhotoUrl(): string {
    return (
      this.patientPhoto ||
      this.patientAny?.photoUrl ||
      this.patientAny?.profilePhotoUrl ||
      this.patientAny?.profileImage ||
      this.patientAny?.imageUrl ||
      ''
    );
  }

  openLogoutModal(): void {
    this.showLogoutModal = true;
  }

  closeLogoutModal(): void {
    this.showLogoutModal = false;
  }

  confirmLogout(): void {
    this.closeLogoutModal();
    this.authService.logout();
  }

  showToastMsg(message: string, type: 'success' | 'danger' | 'info' = 'info'): void {
    this.toastMessage = message;
    this.toastType = type;
    this.showToast = true;
    setTimeout(() => {
      this.showToast = false;
    }, 4000);
  }

  openFeedbackModal(appointmentId: string): void {
    this.feedbackAppointmentId = appointmentId;
    this.feedbackRating = 0;
    this.feedbackTitle = '';
    this.feedbackDescription = '';
    this.hoveredRating = 0;
    this.showFeedbackModal = true;
  }

  closeFeedbackModal(): void {
    this.showFeedbackModal = false;
  }

  setRating(rating: number): void {
    this.feedbackRating = rating;
  }

  setHoveredRating(rating: number): void {
    this.hoveredRating = rating;
  }

  submitFeedback(): void {
    if (!this.feedbackRating) {
      this.showToastMsg('Please select a star rating.', 'info');
      return;
    }
    if (!this.feedbackTitle.trim() || !this.feedbackDescription.trim()) {
      this.showToastMsg('Please enter feedback title and description.', 'info');
      return;
    }

    this.isSubmitting = true;
    this.appointmentService.submitFeedback(
      this.feedbackAppointmentId,
      this.feedbackRating,
      this.feedbackTitle.trim(),
      this.feedbackDescription.trim()
    ).subscribe({
      next: res => {
        this.showToastMsg('Feedback submitted successfully!', 'success');
        this.closeFeedbackModal();
        this.isSubmitting = false;
        this.loadAppointments();
      },
      error: err => {
        console.error('Failed to submit feedback:', err);
        this.isSubmitting = false;
        const msg = err.error?.message || err.error?.data?.error || 'Failed to submit feedback.';
        this.showToastMsg(msg, 'danger');
      }
    });
  }

  getStars(rating: number | undefined): number[] {
    const r = rating || 0;
    return Array(5).fill(0).map((_, i) => i < r ? 1 : 0);
  }
}
