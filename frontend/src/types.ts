export type StationStatus = 'OPERATIONAL' | 'MAINTENANCE' | 'OFFLINE';
export type ConnectorType = 'CCS2' | 'CHADEMO' | 'TYPE_2' | 'NACS' | 'GBT_DC';
export type ConnectorStatus = 'AVAILABLE' | 'RESERVED' | 'CHARGING' | 'FAULTED' | 'OFFLINE';
export type BookingStatus = 'HOLD' | 'CONFIRMED' | 'ACTIVE' | 'COMPLETED' | 'CANCELLED' | 'EXPIRED';
export type SessionStatus = 'INITIATED' | 'CHARGING' | 'PAUSED' | 'COMPLETED' | 'ABORTED';
export type PaymentStatus = 'PENDING' | 'AUTHORIZED' | 'CAPTURED' | 'FAILED' | 'REFUNDED';

export interface ConnectorView {
  id: string;
  chargingPointId: string;
  stationId: string;
  stationName: string;
  code: string;
  connectorType: ConnectorType;
  maxPowerKw: number;
  voltageV: number;
  amperageA: number;
  pricePerKwh: number;
  currency: string;
  status: ConnectorStatus;
  updatedAt: string;
}

export interface ChargingPointView {
  id: string;
  code: string;
  model: string;
  maxTotalPowerKw: number;
  firmwareVersion: string;
  online: boolean;
  connectors: ConnectorView[];
}

export interface StationAvailabilitySummary {
  totalConnectors: number;
  availableConnectors: number;
  reservedConnectors: number;
  chargingConnectors: number;
  faultedOrOfflineConnectors: number;
}

export interface StationView {
  id: string;
  name: string;
  operatorName: string;
  address: string;
  city: string;
  country: string;
  latitude: number;
  longitude: number;
  status: StationStatus;
  source: string;
  externalOcmId?: number | null;
  amenities?: string | null;
  createdAt: string;
  updatedAt: string;
  distanceKm?: number | null;
  availability: StationAvailabilitySummary;
  chargingPoints: ChargingPointView[];
}

export interface BookingView {
  id: string;
  stationId: string;
  stationName: string;
  connectorId: string;
  connectorCode: string;
  userId: string;
  vehiclePlate?: string;
  status: BookingStatus;
  slotStart: string;
  slotEnd: string;
  holdExpiresAt?: string | null;
  holdRemainingSeconds: number;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface SessionView {
  id: string;
  bookingId?: string | null;
  stationId: string;
  stationName: string;
  connectorId: string;
  connectorCode: string;
  connectorType: ConnectorType;
  userId: string;
  vehicleModel: string;
  status: SessionStatus;
  maxPowerKw: number;
  currentPowerKw: number;
  voltageV: number;
  currentA: number;
  energyDeliveredKwh: number;
  batteryCapacityKwh: number;
  initialSocPercent: number;
  socPercent: number;
  targetSocPercent: number;
  batteryTempC: number;
  pricePerKwh: number;
  runningCost: number;
  idleMinutes: number;
  idleFeePerMinute: number;
  idleFeeAmount: number;
  currency: string;
  startedAt: string;
  endedAt?: string | null;
  lastTelemetryAt: string;
  durationSeconds: number;
}

export interface TelemetryEvent {
  sessionId: string;
  stationId: string;
  connectorId: string;
  userId: string;
  status: SessionStatus;
  powerKw: number;
  voltageV: number;
  currentA: number;
  energyDeliveredKwh: number;
  socPercent: number;
  batteryTempC: number;
  runningCost: number;
  timestamp: string;
}

export interface PaymentView {
  id: string;
  sessionId: string;
  bookingId?: string | null;
  stationId?: string | null;
  userId: string;
  invoiceNumber: string;
  energyKwh: number;
  pricePerKwh: number;
  energyCost: number;
  sessionFee: number;
  idleMinutes: number;
  idleFee: number;
  taxAmount: number;
  totalAmount: number;
  currency: string;
  status: PaymentStatus;
  gatewayProvider: string;
  gatewayIntentId: string;
  paymentMethodToken?: string | null;
  failureReason?: string | null;
  createdAt: string;
  paidAt?: string | null;
}

export interface NotificationItem {
  id: string;
  userId: string;
  category: string;
  title: string;
  message: string;
  severity: string;
  referenceId?: string | null;
  createdAt: string;
}

export interface OperatorAnalyticsOverview {
  totalStations: number;
  operationalStations: number;
  maintenanceStations: number;
  totalConnectors: number;
  availableConnectors: number;
  reservedConnectors: number;
  chargingConnectors: number;
  utilizationPercent: number;
  totalBookings: number;
  bookingsByStatus: Record<string, number>;
  cancellationOrExpiryRatePercent: number;
  sessions: {
    totalSessions: number;
    activeChargingSessions: number;
    pausedSessions: number;
    completedSessions: number;
    totalEnergyDeliveredKwh: number;
    averageSessionKwh: number;
    stationBreakdown: Array<{
      stationId: string;
      stationName: string;
      sessionCount: number;
      totalEnergyKwh: number;
    }>;
  };
  payments: {
    totalInvoices: number;
    capturedCount: number;
    pendingCount: number;
    failedCount: number;
    refundedCount: number;
    totalCapturedRevenue: number;
    totalPendingAmount: number;
    totalTaxCollected: number;
    totalRefundedAmount: number;
  };
  totalCapturedRevenue: number;
}

export interface AuthTokenResponse {
  accessToken: string;
  tokenType: string;
  username: string;
  role: 'DRIVER' | 'OPERATOR';
  expiresAt: string;
}

export interface OutboxSummary {
  pendingCount: number;
  publishedCount: number;
  failedCount: number;
}

export interface OcppFrameLog {
  timestamp: string;
  chargePointCode: string;
  action: string;
  messageId: string;
  requestPayload: string;
  responseFrame: string;
}
