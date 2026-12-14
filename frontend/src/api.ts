import type {
  AuthTokenResponse,
  BookingView,
  ConnectorStatus,
  ConnectorType,
  NotificationItem,
  OcppFrameLog,
  OperatorAnalyticsOverview,
  OutboxSummary,
  PaymentView,
  SessionView,
  StationStatus,
  StationView,
} from './types';

let authToken: string | null = null;

export function setAuthToken(token: string | null) {
  authToken = token;
}

async function request<T>(url: string, options?: RequestInit): Promise<T> {
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...((options?.headers as Record<string, string>) ?? {}),
  };
  if (authToken) {
    headers.Authorization = `Bearer ${authToken}`;
  }

  const res = await fetch(url, {
    ...options,
    headers,
  });

  if (!res.ok) {
    let message = `HTTP ${res.status}`;
    try {
      const err = await res.json();
      message = err.message || err.code || message;
    } catch {
      // ignore parse failure
    }
    throw new Error(message);
  }

  return res.json() as Promise<T>;
}

export const evgridApi = {
  issueToken: (username: string, role: 'DRIVER' | 'OPERATOR') =>
    request<AuthTokenResponse>('/api/auth/token', {
      method: 'POST',
      body: JSON.stringify({ username, role }),
    }),

  listStations: (params?: {
    q?: string;
    connectorType?: string;
    availableOnly?: boolean;
    lat?: number;
    lng?: number;
    radiusKm?: number;
  }) => {
    const sp = new URLSearchParams();
    if (params?.q) sp.set('q', params.q);
    if (params?.connectorType) sp.set('connectorType', params.connectorType);
    if (params?.availableOnly) sp.set('availableOnly', 'true');
    if (params?.lat != null && params?.lng != null) {
      sp.set('lat', String(params.lat));
      sp.set('lng', String(params.lng));
      if (params.radiusKm != null) sp.set('radiusKm', String(params.radiusKm));
    }
    const qs = sp.toString();
    return request<StationView[]>(`/api/stations${qs ? `?${qs}` : ''}`);
  },

  registerStation: (payload: {
    name: string;
    operatorName: string;
    address: string;
    city: string;
    country: string;
    latitude: number;
    longitude: number;
    amenities: string;
    chargingPoints: Array<{
      code: string;
      model: string;
      maxTotalPowerKw: number;
      connectors: Array<{
        code: string;
        connectorType: ConnectorType;
        maxPowerKw: number;
        voltageV: number;
        amperageA: number;
        pricePerKwh: number;
        currency: string;
      }>;
    }>;
  }) => request<StationView>('/api/stations', { method: 'POST', body: JSON.stringify(payload) }),

  updateStationStatus: (stationId: string, status: StationStatus) =>
    request<StationView>(`/api/stations/${stationId}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ status }),
    }),

  updateConnectorStatus: (connectorId: string, status: ConnectorStatus, reason: string) =>
    request(`/api/connectors/${connectorId}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ status, reason }),
    }),

  importOpenChargeMap: (payload: {
    latitude: number;
    longitude: number;
    distanceKm: number;
    maxResults: number;
  }) =>
    request<{
      provider: string;
      liveApiUsed: boolean;
      importedCount: number;
      skippedExistingCount: number;
      stations: StationView[];
    }>('/api/stations/import/open-charge-map', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  listBookings: () => request<BookingView[]>('/api/bookings'),

  createBooking: (payload: {
    connectorId: string;
    userId: string;
    vehiclePlate?: string;
    slotStart: string;
    slotEnd: string;
    holdOnly: boolean;
    holdDurationSeconds?: number;
  }) => request<BookingView>('/api/bookings', { method: 'POST', body: JSON.stringify(payload) }),

  confirmBooking: (bookingId: string) =>
    request<BookingView>(`/api/bookings/${bookingId}/confirm`, { method: 'POST' }),

  cancelBooking: (bookingId: string) =>
    request<BookingView>(`/api/bookings/${bookingId}/cancel`, { method: 'POST' }),

  expireOverdueBookings: () =>
    request<{ expiredCount: number }>('/api/bookings/expire-overdue', { method: 'POST' }),

  listSessions: () => request<SessionView[]>('/api/sessions'),

  startSession: (payload: {
    bookingId?: string | null;
    connectorId: string;
    userId: string;
    vehicleModel?: string;
    batteryCapacityKwh?: number;
    initialSocPercent?: number;
    targetSocPercent?: number;
  }) => request<SessionView>('/api/sessions', { method: 'POST', body: JSON.stringify(payload) }),

  pauseSession: (sessionId: string) =>
    request<SessionView>(`/api/sessions/${sessionId}/pause`, { method: 'POST' }),

  resumeSession: (sessionId: string) =>
    request<SessionView>(`/api/sessions/${sessionId}/resume`, { method: 'POST' }),

  simulateIdle: (sessionId: string, minutes = 5) =>
    request<SessionView>(`/api/sessions/${sessionId}/idle?minutes=${minutes}`, { method: 'POST' }),

  stopSession: (sessionId: string) =>
    request<SessionView>(`/api/sessions/${sessionId}/stop`, { method: 'POST' }),

  simulateOcppFrame: (chargePointCode: string, action: string, payload: Record<string, unknown>) =>
    request<{ requestFrame: string; responseFrame: string }>('/api/ocpp/frame', {
      method: 'POST',
      body: JSON.stringify({ chargePointCode, action, payload }),
    }),

  listOcppLogs: () => request<OcppFrameLog[]>('/api/ocpp/logs'),

  listPayments: () => request<PaymentView[]>('/api/payments'),

  capturePayment: (paymentId: string, paymentMethodToken: string) =>
    request<PaymentView>(`/api/payments/${paymentId}/capture`, {
      method: 'POST',
      body: JSON.stringify({ paymentMethodToken }),
    }),

  refundPayment: (paymentId: string) =>
    request<PaymentView>(`/api/payments/${paymentId}/refund`, { method: 'POST' }),

  listNotifications: () => request<NotificationItem[]>('/api/notifications'),

  getAnalyticsOverview: () => request<OperatorAnalyticsOverview>('/api/analytics/overview'),

  getOutboxSummary: () => request<OutboxSummary>('/api/outbox'),
};
