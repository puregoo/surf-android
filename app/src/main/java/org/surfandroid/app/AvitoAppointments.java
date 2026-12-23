package org.surfandroid.app;
final class AvitoAppointments {
 // Do not classify accommodation bookings as service appointments.
 static final String SELECTOR="[data-appointment-id],[data-marker*='appointment']";
 static final String ID="data-appointment-id";
 private AvitoAppointments(){}
}
