import { Injectable } from '@angular/core';
import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

@Injectable({
  providedIn: 'root'
})
export class AppointmentService {
  private readonly baseUrl = 'http://localhost:9090/api/v1/appointments';

  constructor(private readonly http: HttpClient) {}

  getDoctorsWithActiveAccess(): Observable<any> {
    return this.http.get(`${this.baseUrl}/patient/doctors`, this.httpOptions());
  }

  getSlots(doctorId: string, date: string): Observable<any> {
    const params = new HttpParams().set('doctorId', doctorId).set('date', date);
    return this.http.get(`${this.baseUrl}/slots`, {
      ...this.httpOptions(),
      params
    });
  }

  bookAppointment(doctorId: string, appointmentDate: string, timeSlot: string): Observable<any> {
    return this.http.post(
      this.baseUrl,
      {
        doctorId,
        appointmentDate,
        timeSlot
      },
      this.httpOptions()
    );
  }

  getPatientAppointments(): Observable<any> {
    return this.http.get(`${this.baseUrl}/patient/me`, this.httpOptions());
  }

  getDoctorAppointments(): Observable<any> {
    return this.http.get(`${this.baseUrl}/doctor/me`, this.httpOptions());
  }

  updateStatus(appointmentId: string, status: 'CONFIRMED' | 'REJECTED' | 'COMPLETED', reason?: string): Observable<any> {
    return this.http.put(
      `${this.baseUrl}/${encodeURIComponent(appointmentId)}/status`,
      {
        status,
        reason
      },
      this.httpOptions()
    );
  }

  submitFeedback(appointmentId: string, rating: number, feedbackTitle: string, feedbackDescription: string): Observable<any> {
    return this.http.put(
      `${this.baseUrl}/${encodeURIComponent(appointmentId)}/feedback`,
      {
        rating,
        feedbackTitle,
        feedbackDescription
      },
      this.httpOptions()
    );
  }

  reschedule(appointmentId: string, newDate: string, newSlot: string, reason: string): Observable<any> {
    return this.http.put(
      `${this.baseUrl}/${encodeURIComponent(appointmentId)}/reschedule`,
      {
        newDate,
        newSlot,
        reason
      },
      this.httpOptions()
    );
  }

  private httpOptions(): {
    withCredentials: boolean;
    headers?: HttpHeaders;
  } {
    const token = this.getToken();

    return {
      withCredentials: true,
      headers: token
        ? new HttpHeaders({
            Authorization: `Bearer ${token}`
          })
        : undefined
    };
  }

  private getToken(): string {
    const directToken =
      localStorage.getItem('accessToken') ||
      localStorage.getItem('authToken') ||
      localStorage.getItem('token') ||
      sessionStorage.getItem('accessToken') ||
      sessionStorage.getItem('authToken') ||
      sessionStorage.getItem('token') ||
      '';

    if (directToken) {
      return this.cleanToken(directToken);
    }

    const rawUser =
      localStorage.getItem('medverseCurrentUser') ||
      localStorage.getItem('currentUser') ||
      sessionStorage.getItem('medverseCurrentUser') ||
      sessionStorage.getItem('currentUser') ||
      '';

    if (!rawUser) {
      return '';
    }

    try {
      const user = JSON.parse(rawUser);

      const token =
        user?.authToken ||
        user?.accessToken ||
        user?.token ||
        user?.data?.authToken ||
        user?.data?.accessToken ||
        user?.data?.token ||
        '';

      return token ? this.cleanToken(token) : '';
    } catch {
      return '';
    }
  }

  private cleanToken(token: string): string {
    return String(token || '').replace(/^Bearer\s+/i, '').trim();
  }
}
