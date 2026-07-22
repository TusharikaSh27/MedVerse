import { CommonModule } from '@angular/common';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { Subscription } from 'rxjs';

import { SidebarItem } from '../../../core/models/sidebar-item.model';
import { AppointmentService } from '../../../core/services/appointment.service';
import { DoctorService } from '../../../core/services/doctor.service';
import { AuthService } from '../../../core/services/auth.service';

import { EmptyStateComponent } from '../../../shared/components/empty-state/empty-state.component';
import { HealthcareFooterComponent } from '../../../shared/components/healthcare-footer/healthcare-footer.component';
import { LayoutSidebarComponent } from '../../../shared/components/layout-sidebar/layout-sidebar.component';
import { LogoutConfirmModalComponent } from '../../../shared/components/logout-confirm-modal/logout-confirm-modal.component';
import { PageHeaderComponent } from '../../../shared/components/page-header/page-header.component';
import { ToastMessageComponent } from '../../../shared/components/toast-message/toast-message.component';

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
  selector: 'app-doctor-appointments',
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
  templateUrl: './doctor-appointments.component.html',
  styleUrls: ['./doctor-appointments.component.css']
})
export class DoctorAppointmentsComponent implements OnInit, OnDestroy {
  doctor: any = null;

  sidebarItems: SidebarItem[] = [
    { label: 'Dashboard', icon: 'D', route: '/doctor/home', exact: true },
    { label: 'Emergency Lookup', icon: 'E', route: '/doctor/emergency-lookup', exact: true },
    { label: 'Patient Care', icon: 'C', route: '/doctor/patient-care', exact: true },
    { label: 'Doctor Profile', icon: 'P', route: '/doctor/profile', exact: true },
    { label: 'Appointments', icon: 'A', route: '/doctor/appointments', exact: true },
    { label: 'Notifications', icon: 'N', route: '/doctor/notifications', exact: true },
    { label: 'Help & Support', icon: 'H', route: '/doctor/support', exact: true }
  ];

  appointments: AppointmentDetails[] = [];

  isLoading = true;
  isSubmittingAction = false;
  todayStr = '';

  // Modals state
  showLogoutModal = false;
  showRejectModal = false;
  showRescheduleModal = false;

  // Selected appointment for actions
  activeAppointment: AppointmentDetails | null = null;

  // Reject Form
  rejectReason = '';

  // Reschedule Form
  newDate = '';
  newSlot = '';
  rescheduleReason = '';
  slots: SlotInfo[] = [];
  isLoadingSlots = false;
  rescheduleMinDate = '';

  // Feedback viewer state
  showFeedbackViewerModal = false;
  viewerFeedback: { rating?: number; title?: string; description?: string } = {};

  // Verification dialog
  showVerificationModal = false;
  verificationTitle = '';
  verificationMessage = '';
  verificationCallback: (() => void) | null = null;

  // Toast
  showToast = false;
  toastMessage = '';
  toastType: 'success' | 'danger' | 'info' = 'info';

  private readonly subscriptions = new Subscription();

  constructor(
    private readonly appointmentService: AppointmentService,
    private readonly doctorService: DoctorService,
    private readonly authService: AuthService
  ) {
    this.doctor = this.doctorService.getCurrentDoctor();
    const today = new Date();
    const yyyy = today.getFullYear();
    const mm = String(today.getMonth() + 1).padStart(2, '0');
    const dd = String(today.getDate()).padStart(2, '0');
    this.todayStr = `${yyyy}-${mm}-${dd}`;
  }

  ngOnInit(): void {
    this.subscriptions.add(
      this.doctorService.getDoctor().subscribe(doctor => {
        this.doctor = doctor;
      })
    );

    this.loadAppointments();
  }

  ngOnDestroy(): void {
    this.subscriptions.unsubscribe();
  }

  loadAppointments(): void {
    this.isLoading = true;
    this.subscriptions.add(
      this.appointmentService.getDoctorAppointments().subscribe({
        next: res => {
          this.appointments = res.data || [];
          this.isLoading = false;
        },
        error: err => {
          console.error('Failed to load doctor appointments:', err);
          this.isLoading = false;
          this.showToastMsg('Failed to load appointments list.', 'danger');
        }
      })
    );
  }

  triggerConfirm(app: AppointmentDetails): void {
    this.verificationTitle = 'Confirm Appointment';
    this.verificationMessage = `Are you sure you want to confirm the appointment request from "${app.patientName}" on ${app.appointmentDate} at ${app.timeSlot}?`;
    this.verificationCallback = () => this.confirmAppointment(app);
    this.showVerificationModal = true;
  }

  confirmAppointment(app: AppointmentDetails): void {
    this.isSubmittingAction = true;
    this.appointmentService.updateStatus(app.appointmentId, 'CONFIRMED').subscribe({
      next: () => {
        this.showToastMsg('Appointment confirmed successfully.', 'success');
        this.isSubmittingAction = false;
        this.loadAppointments();
      },
      error: err => {
        console.error('Confirm failed:', err);
        this.isSubmittingAction = false;
        this.showToastMsg('Failed to confirm appointment.', 'danger');
      }
    });
  }

  openRejectModal(app: AppointmentDetails): void {
    this.activeAppointment = app;
    this.rejectReason = '';
    this.showRejectModal = true;
  }

  closeRejectModal(): void {
    this.showRejectModal = false;
    this.activeAppointment = null;
    this.rejectReason = '';
  }

  triggerRejectSubmit(): void {
    if (!this.activeAppointment || !this.rejectReason.trim()) {
      this.showToastMsg('Please enter a rejection reason.', 'info');
      return;
    }
    this.verificationTitle = 'Reject Appointment';
    this.verificationMessage = `Are you sure you want to reject this appointment request from "${this.activeAppointment.patientName}"?`;
    this.verificationCallback = () => this.submitReject();
    this.showVerificationModal = true;
  }

  submitReject(): void {
    this.isSubmittingAction = true;
    this.appointmentService.updateStatus(this.activeAppointment!.appointmentId, 'REJECTED', this.rejectReason).subscribe({
      next: () => {
        this.showToastMsg('Appointment rejected.', 'success');
        this.closeRejectModal();
        this.isSubmittingAction = false;
        this.loadAppointments();
      },
      error: err => {
        console.error('Reject failed:', err);
        this.isSubmittingAction = false;
        this.showToastMsg('Failed to reject appointment.', 'danger');
      }
    });
  }

  openRescheduleModal(app: AppointmentDetails): void {
    this.activeAppointment = app;
    this.newDate = '';
    this.newSlot = '';
    this.rescheduleReason = '';
    this.slots = [];

    const today = new Date();
    today.setHours(0, 0, 0, 0);

    const original = new Date(app.appointmentDate);
    original.setHours(0, 0, 0, 0);

    const target = original.getTime() > today.getTime() ? original : today;

    const yyyy = target.getFullYear();
    const mm = String(target.getMonth() + 1).padStart(2, '0');
    const dd = String(target.getDate()).padStart(2, '0');
    this.rescheduleMinDate = `${yyyy}-${mm}-${dd}`;

    this.showRescheduleModal = true;
  }

  closeRescheduleModal(): void {
    this.showRescheduleModal = false;
    this.activeAppointment = null;
    this.newDate = '';
    this.newSlot = '';
    this.rescheduleReason = '';
    this.slots = [];
  }

  onRescheduleDateChange(): void {
    this.newSlot = '';
    this.slots = [];
    if (!this.activeAppointment || !this.newDate) {
      return;
    }

    this.isLoadingSlots = true;
    // Doctor checks slots for themselves: using their doctorId
    this.appointmentService.getSlots(this.activeAppointment.doctorId, this.newDate).subscribe({
      next: res => {
        this.slots = res.data || [];
        this.isLoadingSlots = false;
      },
      error: err => {
        console.error('Failed to load slots for doctor:', err);
        this.isLoadingSlots = false;
        this.showToastMsg('Failed to fetch available slots.', 'danger');
      }
    });
  }

  triggerRescheduleSubmit(): void {
    if (!this.activeAppointment || !this.newDate || !this.newSlot || !this.rescheduleReason.trim()) {
      this.showToastMsg('Please select a date, slot, and enter a reason.', 'info');
      return;
    }
    this.verificationTitle = 'Reschedule Appointment';
    this.verificationMessage = `Are you sure you want to reschedule this appointment for Patient "${this.activeAppointment.patientName}" to ${this.newDate} at ${this.newSlot}?`;
    this.verificationCallback = () => this.submitReschedule();
    this.showVerificationModal = true;
  }

  submitReschedule(): void {
    this.isSubmittingAction = true;
    this.appointmentService.reschedule(
      this.activeAppointment!.appointmentId,
      this.newDate,
      this.newSlot,
      this.rescheduleReason
    ).subscribe({
      next: () => {
        this.showToastMsg('Appointment rescheduled successfully.', 'success');
        this.closeRescheduleModal();
        this.isSubmittingAction = false;
        this.loadAppointments();
      },
      error: err => {
        console.error('Reschedule failed:', err);
        this.isSubmittingAction = false;
        const msg = err.error?.message || err.error?.data?.error || 'Failed to reschedule. Date/Slot might be blocked already.';
        this.showToastMsg(msg, 'danger');
      }
    });
  }

  proceedWithVerification(): void {
    this.showVerificationModal = false;
    if (this.verificationCallback) {
      this.verificationCallback();
      this.verificationCallback = null;
    }
  }

  cancelVerification(): void {
    this.showVerificationModal = false;
    this.verificationCallback = null;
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
      case 'COMPLETED':
        return 'status-completed';
      default:
        return 'status-unknown';
    }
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

  get doctorBadgeText(): string {
    const id = this.doctor?.doctorId || this.doctor?.userId || this.doctor?.id || 'Doctor';
    return `ID: ${id}`;
  }

  get doctorAvatarText(): string {
    const name = this.doctor?.fullName || this.doctor?.name || this.doctor?.email || 'Doctor';
    return String(name)
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map(part => part.charAt(0).toUpperCase())
      .join('') || 'D';
  }

  get doctorPhotoUrl(): string {
    return this.doctor?.profileImage || this.doctor?.photoUrl || '';
  }

  triggerDone(app: AppointmentDetails): void {
    this.verificationTitle = 'Mark as Completed';
    this.verificationMessage = `Are you sure you want to mark the appointment with "${app.patientName}" as completed?`;
    this.verificationCallback = () => this.completeAppointment(app);
    this.showVerificationModal = true;
  }

  completeAppointment(app: AppointmentDetails): void {
    this.isSubmittingAction = true;
    this.appointmentService.updateStatus(app.appointmentId, 'COMPLETED').subscribe({
      next: () => {
        this.showToastMsg('Appointment marked as completed.', 'success');
        this.isSubmittingAction = false;
        this.loadAppointments();
      },
      error: err => {
        console.error('Complete failed:', err);
        this.isSubmittingAction = false;
        this.showToastMsg('Failed to complete appointment.', 'danger');
      }
    });
  }

  viewFeedbackDetails(app: AppointmentDetails): void {
    this.viewerFeedback = {
      rating: app.rating,
      title: app.feedbackTitle,
      description: app.feedbackDescription
    };
    this.showFeedbackViewerModal = true;
  }

  closeFeedbackViewerModal(): void {
    this.showFeedbackViewerModal = false;
    this.viewerFeedback = {};
  }

  getStars(rating: number | undefined): number[] {
    const r = rating || 0;
    return Array(5).fill(0).map((_, i) => i < r ? 1 : 0);
  }
}
