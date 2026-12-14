import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  Activity,
  BarChart3,
  BatteryCharging,
  Bell,
  CalendarClock,
  CheckCircle2,
  CreditCard,
  Globe,
  Lock,
  MapPin,
  Pause,
  Play,
  Plus,
  RefreshCw,
  ShieldAlert,
  Square,
  Zap,
} from 'lucide-react';
import { evgridApi, setAuthToken } from './api';
import { StationMap } from './components/StationMap';
import { useEvGridWebSocket } from './useEvGridWebSocket';
import type {
  BookingView,
  ConnectorType,
  ConnectorView,
  NotificationItem,
  OcppFrameLog,
  OperatorAnalyticsOverview,
  OutboxSummary,
  PaymentView,
  SessionView,
  StationView,
  TelemetryEvent,
} from './types';

type TabKey = 'map' | 'bookings' | 'sessions' | 'payments' | 'analytics';

function statusBadgeClass(status: string): string {
  switch (status) {
    case 'OPERATIONAL':
    case 'AVAILABLE':
    case 'CONFIRMED':
    case 'CAPTURED':
    case 'COMPLETED':
      return 'badge-green';
    case 'CHARGING':
    case 'ACTIVE':
      return 'badge-blue';
    case 'RESERVED':
    case 'HOLD':
    case 'PENDING':
    case 'PAUSED':
      return 'badge-amber';
    case 'MAINTENANCE':
    case 'REFUNDED':
      return 'badge-purple';
    default:
      return 'badge-red';
  }
}

export default function App() {
  const [activeTab, setActiveTab] = useState<TabKey>('map');
  const [driverId, setDriverId] = useState('operator-admin');
  const [role, setRole] = useState<'DRIVER' | 'OPERATOR'>('OPERATOR');
  const [authReady, setAuthReady] = useState(false);

  const [stations, setStations] = useState<StationView[]>([]);
  const [selectedStationId, setSelectedStationId] = useState<string | null>(null);
  const [bookings, setBookings] = useState<BookingView[]>([]);
  const [sessions, setSessions] = useState<SessionView[]>([]);
  const [payments, setPayments] = useState<PaymentView[]>([]);
  const [notifications, setNotifications] = useState<NotificationItem[]>([]);
  const [analytics, setAnalytics] = useState<OperatorAnalyticsOverview | null>(null);
  const [outbox, setOutbox] = useState<OutboxSummary | null>(null);
  const [ocppLogs, setOcppLogs] = useState<OcppFrameLog[]>([]);

  const [searchQuery, setSearchQuery] = useState('');
  const [connectorFilter, setConnectorFilter] = useState('');
  const [availableOnly, setAvailableOnly] = useState(false);
  const [nearCenterOnly, setNearCenterOnly] = useState(false);
  const [radiusKm, setRadiusKm] = useState(15);

  const [mapCenter, setMapCenter] = useState({ lat: 18.5204, lng: 73.8567 });
  const [toast, setToast] = useState<{ kind: 'success' | 'error'; text: string } | null>(null);

  // Modals
  const [bookingModalConnector, setBookingModalConnector] = useState<ConnectorView | null>(null);
  const [holdOnly, setHoldOnly] = useState(true);
  const [holdDurationSec, setHoldDurationSec] = useState(180);
  const [slotOffsetMin, setSlotOffsetMin] = useState(1);
  const [slotDurationMin, setSlotDurationMin] = useState(45);
  const [vehiclePlate, setVehiclePlate] = useState('MH-12-EV-8842');
  const [raceResult, setRaceResult] = useState<{ winners: number; blocked: number; sampleError?: string } | null>(null);

  const [showRegisterModal, setShowRegisterModal] = useState(false);
  const [newStation, setNewStation] = useState({
    name: 'FC Road Deccan Ultra Hub',
    operatorName: 'EVGrid Core Network',
    address: '124 Fergusson College Rd',
    city: 'Pune, MH',
    country: 'IN',
    latitude: 18.5226,
    longitude: 73.8415,
    amenities: '24/7 Access, Lounge, Wi-Fi',
    connectorType: 'CCS2' as ConnectorType,
    maxPowerKw: 180,
    pricePerKwh: 0.43,
  });

  const showToast = useCallback((kind: 'success' | 'error', text: string) => {
    setToast({ kind, text });
    window.setTimeout(() => {
      setToast((prev) => (prev?.text === text ? null : prev));
    }, 4500);
  }, []);

  // Issue JWT whenever active user or role changes
  useEffect(() => {
    let active = true;
    void evgridApi
      .issueToken(driverId || 'ev-driver-1', role)
      .then((res) => {
        if (!active) return;
        setAuthToken(res.accessToken);
        setAuthReady(true);
      })
      .catch(() => {
        if (active) setAuthReady(true);
      });
    return () => {
      active = false;
    };
  }, [driverId, role]);

  const refreshStations = useCallback(async () => {
    try {
      const data = await evgridApi.listStations({
        q: searchQuery || undefined,
        connectorType: connectorFilter || undefined,
        availableOnly,
        lat: nearCenterOnly ? mapCenter.lat : undefined,
        lng: nearCenterOnly ? mapCenter.lng : undefined,
        radiusKm: nearCenterOnly ? radiusKm : undefined,
      });
      setStations(data);
      setSelectedStationId((prev) => prev ?? (data[0]?.id ?? null));
    } catch (err) {
      showToast('error', (err as Error).message);
    }
  }, [searchQuery, connectorFilter, availableOnly, nearCenterOnly, mapCenter, radiusKm, showToast]);

  const refreshBookings = useCallback(async () => {
    if (!authReady) return;
    try {
      setBookings(await evgridApi.listBookings());
    } catch {
      // ignore
    }
  }, [authReady]);

  const refreshSessions = useCallback(async () => {
    if (!authReady) return;
    try {
      setSessions(await evgridApi.listSessions());
      setOcppLogs(await evgridApi.listOcppLogs());
    } catch {
      // ignore
    }
  }, [authReady]);

  const refreshPayments = useCallback(async () => {
    if (!authReady) return;
    try {
      setPayments(await evgridApi.listPayments());
    } catch {
      // ignore
    }
  }, [authReady]);

  const refreshAnalytics = useCallback(async () => {
    if (!authReady || role !== 'OPERATOR') {
      setAnalytics(null);
      setOutbox(null);
      return;
    }
    try {
      const [overview, outboxSummary] = await Promise.all([
        evgridApi.getAnalyticsOverview(),
        evgridApi.getOutboxSummary(),
      ]);
      setAnalytics(overview);
      setOutbox(outboxSummary);
    } catch {
      // ignore
    }
  }, [authReady, role]);

  const refreshNotifications = useCallback(async () => {
    if (!authReady) return;
    try {
      setNotifications(await evgridApi.listNotifications());
    } catch {
      // ignore
    }
  }, [authReady]);

  const refreshAll = useCallback(async () => {
    await Promise.all([
      refreshStations(),
      refreshBookings(),
      refreshSessions(),
      refreshPayments(),
      refreshAnalytics(),
      refreshNotifications(),
    ]);
  }, [refreshStations, refreshBookings, refreshSessions, refreshPayments, refreshAnalytics, refreshNotifications]);

  useEffect(() => {
    if (authReady) {
      void refreshAll();
    }
  }, [authReady, refreshAll]);

  const handleTelemetry = useCallback((event: TelemetryEvent) => {
    setSessions((prev) =>
      prev.map((s) =>
        s.id === event.sessionId
          ? {
              ...s,
              status: event.status,
              currentPowerKw: event.powerKw,
              voltageV: event.voltageV,
              currentA: event.currentA,
              energyDeliveredKwh: event.energyDeliveredKwh,
              socPercent: event.socPercent,
              batteryTempC: event.batteryTempC,
              runningCost: event.runningCost,
              lastTelemetryAt: event.timestamp,
            }
          : s
      )
    );
  }, []);

  const wsConnected = useEvGridWebSocket({
    onTelemetry: handleTelemetry,
    onStationUpdate: () => {
      void refreshStations();
      void refreshAnalytics();
    },
    onBookingUpdate: () => {
      void refreshBookings();
      void refreshStations();
      void refreshAnalytics();
    },
    onSessionLifecycle: () => {
      void refreshSessions();
      void refreshStations();
      void refreshPayments();
      void refreshAnalytics();
    },
    onPaymentUpdate: () => {
      void refreshPayments();
      void refreshAnalytics();
    },
    onNotification: (item) => {
      setNotifications((prev) => [item, ...prev.filter((x) => x.id !== item.id)].slice(0, 50));
    },
  });

  useEffect(() => {
    const id = window.setInterval(() => {
      setBookings((prev) =>
        prev.map((b) =>
          b.status === 'HOLD' && b.holdRemainingSeconds > 0
            ? { ...b, holdRemainingSeconds: Math.max(0, b.holdRemainingSeconds - 1) }
            : b
        )
      );
    }, 1000);
    return () => window.clearInterval(id);
  }, []);

  const selectedStation = useMemo(
    () => stations.find((s) => s.id === selectedStationId) ?? stations[0] ?? null,
    [stations, selectedStationId]
  );

  const allConnectors = useMemo(
    () => stations.flatMap((s) => s.chargingPoints.flatMap((cp) => cp.connectors)),
    [stations]
  );

  const handleCreateBooking = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!bookingModalConnector) return;
    const now = Date.now();
    const slotStart = new Date(now + slotOffsetMin * 60_000).toISOString();
    const slotEnd = new Date(now + (slotOffsetMin + slotDurationMin) * 60_000).toISOString();
    try {
      const created = await evgridApi.createBooking({
        connectorId: bookingModalConnector.id,
        userId: driverId,
        vehiclePlate,
        slotStart,
        slotEnd,
        holdOnly,
        holdDurationSeconds: holdDurationSec,
      });
      showToast(
        'success',
        created.status === 'HOLD'
          ? `Hold acquired on ${created.connectorCode} (${created.holdRemainingSeconds}s TTL)`
          : `Confirmed slot on ${created.connectorCode}`
      );
      setBookingModalConnector(null);
      setActiveTab('bookings');
      await refreshAll();
    } catch (err) {
      showToast('error', (err as Error).message);
    }
  };

  const handleConcurrencyRaceTest = async (connectorId: string) => {
    setRaceResult(null);
    const start = new Date(Date.now() + 90 * 60_000).toISOString();
    const end = new Date(Date.now() + 150 * 60_000).toISOString();

    const attempts = Array.from({ length: 12 }, (_, idx) =>
      evgridApi
        .createBooking({
          connectorId,
          userId: `racer-${idx + 1}`,
          vehiclePlate: `RACE-${idx + 1}`,
          slotStart: start,
          slotEnd: end,
          holdOnly: true,
          holdDurationSeconds: 120,
        })
        .then(() => ({ ok: true as const }))
        .catch((err: Error) => ({ ok: false as const, message: err.message }))
    );

    const results = await Promise.all(attempts);
    const winners = results.filter((r) => r.ok).length;
    const blocked = results.filter((r) => !r.ok).length;
    const sampleErr = results.find((r) => !r.ok);
    setRaceResult({
      winners,
      blocked,
      sampleError: sampleErr && !sampleErr.ok ? sampleErr.message : undefined,
    });
    showToast('success', `Concurrency Lock Test: ${winners} winner, ${blocked} double-bookings prevented!`);
    await refreshAll();
  };

  const handleQuickStartSession = async (connector: ConnectorView, bookingId?: string) => {
    try {
      const session = await evgridApi.startSession({
        bookingId: bookingId ?? null,
        connectorId: connector.id,
        userId: driverId,
        vehicleModel: 'Hyundai Ioniq 5 (77.4 kWh)',
        batteryCapacityKwh: 77.4,
        initialSocPercent: 24,
        targetSocPercent: 85,
      });
      showToast('success', `Charging started on ${session.connectorCode} — live telemetry streaming`);
      setActiveTab('sessions');
      await refreshAll();
    } catch (err) {
      showToast('error', (err as Error).message);
    }
  };

  const handleOcmSync = async () => {
    try {
      const res = await evgridApi.importOpenChargeMap({
        latitude: mapCenter.lat,
        longitude: mapCenter.lng,
        distanceKm: 15,
        maxResults: 5,
      });
      showToast(
        'success',
        `${res.provider}: Imported ${res.importedCount} stations (${res.liveApiUsed ? 'Live OCM API' : 'Curated OCM Fallback'})`
      );
      await refreshAll();
    } catch (err) {
      showToast('error', (err as Error).message);
    }
  };

  const handleRegisterStation = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const created = await evgridApi.registerStation({
        name: newStation.name,
        operatorName: newStation.operatorName,
        address: newStation.address,
        city: newStation.city,
        country: newStation.country,
        latitude: newStation.latitude,
        longitude: newStation.longitude,
        amenities: newStation.amenities,
        chargingPoints: [
          {
            code: 'CP-NEW-01',
            model: 'Kempower Hyper 200',
            maxTotalPowerKw: newStation.maxPowerKw,
            connectors: [
              {
                code: 'C1',
                connectorType: newStation.connectorType,
                maxPowerKw: newStation.maxPowerKw,
                voltageV: 800,
                amperageA: 250,
                pricePerKwh: newStation.pricePerKwh,
                currency: 'USD',
              },
            ],
          },
        ],
      });
      setShowRegisterModal(false);
      setSelectedStationId(created.id);
      showToast('success', `Registered ${created.name}`);
      await refreshAll();
    } catch (err) {
      showToast('error', (err as Error).message);
    }
  };

  const handleOcppDemo = async (action: 'BootNotification' | 'Heartbeat' | 'MeterValues') => {
    try {
      const activeSession = sessions.find((s) => s.status === 'CHARGING');
      const payload =
        action === 'BootNotification'
          ? { model: 'Alpitronic HYC300', vendor: 'EVGrid' }
          : action === 'MeterValues' && activeSession
            ? {
                sessionId: activeSession.id,
                energyKwh: Number((activeSession.energyDeliveredKwh + 2.5).toFixed(2)),
                powerKw: activeSession.maxPowerKw * 0.9,
                socPercent: Math.min(99, activeSession.socPercent + 3),
              }
            : {};
      const res = await evgridApi.simulateOcppFrame('CP-EMB-01', action, payload);
      showToast('success', `OCPP ${action} -> ${res.responseFrame}`);
      await refreshSessions();
    } catch (err) {
      showToast('error', (err as Error).message);
    }
  };

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="brand">
          <div className="brand-icon">
            <Zap size={20} />
          </div>
          <div>
            <h1>EVGrid Platform</h1>
            <p>Centralized EV Charging Network &amp; Telemetry</p>
          </div>
        </div>

        <nav className="nav-tabs">
          <button className={`nav-tab ${activeTab === 'map' ? 'active' : ''}`} onClick={() => setActiveTab('map')}>
            <MapPin size={16} /> Network &amp; Map
          </button>
          <button className={`nav-tab ${activeTab === 'bookings' ? 'active' : ''}`} onClick={() => setActiveTab('bookings')}>
            <CalendarClock size={16} /> Bookings ({bookings.length})
          </button>
          <button className={`nav-tab ${activeTab === 'sessions' ? 'active' : ''}`} onClick={() => setActiveTab('sessions')}>
            <BatteryCharging size={16} /> Charging ({sessions.filter((s) => s.status === 'CHARGING').length} active)
          </button>
          <button className={`nav-tab ${activeTab === 'payments' ? 'active' : ''}`} onClick={() => setActiveTab('payments')}>
            <CreditCard size={16} /> Billing ({payments.length})
          </button>
          <button className={`nav-tab ${activeTab === 'analytics' ? 'active' : ''}`} onClick={() => setActiveTab('analytics')}>
            <BarChart3 size={16} /> Operator Analytics
          </button>
        </nav>

        <div className="topbar-right">
          <select
            className="select"
            style={{ padding: '6px 8px', fontSize: '0.78rem' }}
            value={role}
            onChange={(e) => {
              const nextRole = e.target.value as 'DRIVER' | 'OPERATOR';
              setRole(nextRole);
              setDriverId(nextRole === 'OPERATOR' ? 'operator-admin' : 'ev-driver-1');
            }}
            title="JWT Role Switcher"
          >
            <option value="OPERATOR">JWT: OPERATOR</option>
            <option value="DRIVER">JWT: DRIVER</option>
          </select>
          <input
            className="driver-input"
            value={driverId}
            onChange={(e) => setDriverId(e.target.value)}
            title="Active JWT Subject"
            placeholder="User ID"
          />
          <span className="ws-pill" title="WebSocket STOMP real-time stream">
            <span className={`ws-dot ${wsConnected ? 'on' : 'off'}`} />
            {wsConnected ? 'Live WS' : 'Reconnecting'}
          </span>
        </div>
      </header>

      <main className="main-content">
        {activeTab === 'map' && (
          <div style={{ display: 'grid', gap: 20 }}>
            <div className="card">
              <div className="toolbar" style={{ marginBottom: 0 }}>
                <input
                  className="input"
                  style={{ minWidth: 200, flex: 1 }}
                  placeholder="Search stations, city, operator..."
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                />
                <select
                  className="select"
                  value={connectorFilter}
                  onChange={(e) => setConnectorFilter(e.target.value)}
                >
                  <option value="">All Connectors</option>
                  <option value="CCS2">CCS2</option>
                  <option value="NACS">NACS</option>
                  <option value="TYPE_2">Type 2</option>
                  <option value="CHADEMO">CHAdeMO</option>
                  <option value="GBT_DC">GB/T DC</option>
                </select>
                <label style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: '0.85rem' }}>
                  <input
                    type="checkbox"
                    checked={availableOnly}
                    onChange={(e) => setAvailableOnly(e.target.checked)}
                  />
                  Available only
                </label>
                <label style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: '0.85rem' }}>
                  <input
                    type="checkbox"
                    checked={nearCenterOnly}
                    onChange={(e) => setNearCenterOnly(e.target.checked)}
                  />
                  Haversine Radius ({radiusKm} km)
                </label>
                {nearCenterOnly && (
                  <input
                    className="input"
                    style={{ width: 72 }}
                    type="number"
                    min={1}
                    max={200}
                    value={radiusKm}
                    onChange={(e) => setRadiusKm(Number(e.target.value))}
                  />
                )}
                <button className="btn" onClick={() => void refreshStations()}>
                  <RefreshCw size={15} /> Refresh
                </button>
                <button
                  className="btn btn-blue"
                  disabled={role !== 'OPERATOR'}
                  title={role !== 'OPERATOR' ? 'Requires ROLE_OPERATOR JWT' : 'Import nearby stations from Open Charge Map'}
                  onClick={() => void handleOcmSync()}
                >
                  <Globe size={15} /> Sync OCM
                </button>
                <button
                  className="btn btn-primary"
                  disabled={role !== 'OPERATOR'}
                  title={role !== 'OPERATOR' ? 'Requires ROLE_OPERATOR JWT' : 'Register a new station'}
                  onClick={() => setShowRegisterModal(true)}
                >
                  <Plus size={15} /> Register Station
                </button>
              </div>
            </div>

            <div className="grid-2">
              <div className="card">
                <div className="card-header">
                  <h2 className="card-title">
                    <MapPin size={17} /> OpenStreetMap Station Discovery
                  </h2>
                  <span className="muted">{stations.length} stations loaded</span>
                </div>
                <StationMap
                  stations={stations}
                  selectedStationId={selectedStation?.id ?? null}
                  onSelectStation={(st) => setSelectedStationId(st.id)}
                  onMapCenterChange={(lat, lng) => setMapCenter({ lat, lng })}
                />
              </div>

              <div className="card">
                <div className="card-header">
                  <h2 className="card-title">
                    <Zap size={17} /> Station Directory
                  </h2>
                  <span className="muted">Click a station to manage connectors</span>
                </div>
                <div className="station-list">
                  {stations.map((st) => (
                    <div
                      key={st.id}
                      className={`station-item ${selectedStation?.id === st.id ? 'selected' : ''}`}
                      onClick={() => setSelectedStationId(st.id)}
                    >
                      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 8 }}>
                        <div>
                          <strong>{st.name}</strong>
                          <div className="muted">
                            {st.address}, {st.city} &bull; {st.operatorName}
                            {st.distanceKm != null && <> &bull; <strong>{st.distanceKm.toFixed(2)} km</strong></>}
                          </div>
                        </div>
                        <span className={`badge ${statusBadgeClass(st.status)}`}>{st.status}</span>
                      </div>
                      <div style={{ display: 'flex', gap: 10, marginTop: 8, fontSize: '0.78rem', flexWrap: 'wrap' }}>
                        <span className="badge badge-green">{st.availability.availableConnectors} Available</span>
                        <span className="badge badge-amber">{st.availability.reservedConnectors} Reserved</span>
                        <span className="badge badge-blue">{st.availability.chargingConnectors} Charging</span>
                        <span className="badge badge-muted">{st.source}</span>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            </div>

            {selectedStation && (
              <div className="card">
                <div className="card-header">
                  <div>
                    <h2 className="card-title">{selectedStation.name}</h2>
                    <div className="muted">
                      {selectedStation.address}, {selectedStation.city} &bull; Amenities: {selectedStation.amenities || 'Standard'}
                    </div>
                  </div>
                  <div style={{ display: 'flex', gap: 8 }}>
                    <button
                      className="btn btn-sm"
                      disabled={role !== 'OPERATOR'}
                      onClick={async () => {
                        try {
                          const next = selectedStation.status === 'OPERATIONAL' ? 'MAINTENANCE' : 'OPERATIONAL';
                          await evgridApi.updateStationStatus(selectedStation.id, next);
                          showToast('success', `Station status updated to ${next}`);
                          await refreshAll();
                        } catch (err) {
                          showToast('error', (err as Error).message);
                        }
                      }}
                    >
                      Toggle {selectedStation.status === 'OPERATIONAL' ? 'Maintenance' : 'Operational'}
                    </button>
                  </div>
                </div>

                {selectedStation.chargingPoints.map((cp) => (
                  <div key={cp.id} style={{ marginTop: 14 }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 8 }}>
                      <strong>
                        {cp.code} &mdash; {cp.model} ({cp.maxTotalPowerKw} kW)
                      </strong>
                      <span className="muted">{cp.firmwareVersion}</span>
                    </div>
                    <div className="connector-grid">
                      {cp.connectors.map((c) => (
                        <div key={c.id} className="connector-card">
                          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                            <strong>{c.code} ({c.connectorType})</strong>
                            <span className={`badge ${statusBadgeClass(c.status)}`}>{c.status}</span>
                          </div>
                          <div className="muted">
                            {c.maxPowerKw} kW &bull; {c.voltageV}V / {c.amperageA}A
                          </div>
                          <div>
                            <strong>${Number(c.pricePerKwh).toFixed(2)}</strong> <span className="muted">/ kWh</span>
                          </div>
                          <div style={{ display: 'flex', gap: 6, marginTop: 4, flexWrap: 'wrap' }}>
                            <button
                              className="btn btn-sm btn-amber"
                              disabled={selectedStation.status !== 'OPERATIONAL' || c.status === 'FAULTED' || c.status === 'OFFLINE'}
                              onClick={() => setBookingModalConnector(c)}
                            >
                              <Lock size={13} /> Hold / Book
                            </button>
                            <button
                              className="btn btn-sm btn-primary"
                              disabled={selectedStation.status !== 'OPERATIONAL' || c.status !== 'AVAILABLE'}
                              onClick={() => void handleQuickStartSession(c)}
                            >
                              <Play size={13} /> Plug &amp; Charge
                            </button>
                          </div>
                        </div>
                      ))}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        )}

        {activeTab === 'bookings' && (
          <div style={{ display: 'grid', gap: 20 }}>
            <div className="card">
              <div className="card-header">
                <div>
                  <h2 className="card-title">
                    <ShieldAlert size={18} /> Double-Booking Prevention &amp; Concurrency Lab
                  </h2>
                  <p className="muted" style={{ margin: '4px 0 0' }}>
                    Redis/in-memory atomic TTL holds + PostgreSQL <code>SELECT ... FOR UPDATE</code> + <code>@Version</code> + <code>btree_gist</code> exclusion constraint.
                  </p>
                </div>
                <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                  <button
                    className="btn btn-blue"
                    disabled={allConnectors.length === 0}
                    onClick={() => {
                      const target = allConnectors.find((c) => c.status === 'AVAILABLE') ?? allConnectors[0];
                      if (target) void handleConcurrencyRaceTest(target.id);
                    }}
                  >
                    <Lock size={15} /> Simulate 12x Concurrent Booking Race
                  </button>
                  <button
                    className="btn btn-amber"
                    onClick={async () => {
                      const res = await evgridApi.expireOverdueBookings();
                      showToast('success', `Expired ${res.expiredCount} overdue holds`);
                      await refreshAll();
                    }}
                  >
                    Expire Overdue Holds Now
                  </button>
                </div>
              </div>

              {raceResult && (
                <div style={{ padding: 12, borderRadius: 10, background: 'var(--surface-2)', border: '1px solid var(--border)' }}>
                  <strong>Race Test Result:</strong>{' '}
                  <span className="badge badge-green">{raceResult.winners} Confirmed Winner</span>{' '}
                  <span className="badge badge-red">{raceResult.blocked} Concurrent Conflicts Blocked</span>
                  {raceResult.sampleError && (
                    <div className="muted" style={{ marginTop: 6 }}>
                      Conflict response: <code>{raceResult.sampleError}</code>
                    </div>
                  )}
                </div>
              )}
            </div>

            <div className="card">
              <div className="card-header">
                <h2 className="card-title">Active &amp; Historical Reservations</h2>
                <button className="btn btn-sm" onClick={() => void refreshBookings()}>
                  <RefreshCw size={14} /> Refresh
                </button>
              </div>
              <div style={{ overflowX: 'auto' }}>
                <table className="table">
                  <thead>
                    <tr>
                      <th>Station / Connector</th>
                      <th>Driver / Plate</th>
                      <th>Slot Window</th>
                      <th>Status</th>
                      <th>Hold TTL</th>
                      <th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {bookings.length === 0 && (
                      <tr>
                        <td colSpan={6} className="muted">No bookings yet. Select an available connector on the map to create a hold or booking.</td>
                      </tr>
                    )}
                    {bookings.map((b) => (
                      <tr key={b.id}>
                        <td>
                          <strong>{b.stationName}</strong>
                          <div className="muted">{b.connectorCode}</div>
                        </td>
                        <td>
                          {b.userId}
                          <div className="muted">{b.vehiclePlate || '—'}</div>
                        </td>
                        <td>
                          <div>{new Date(b.slotStart).toLocaleTimeString()}</div>
                          <div className="muted">to {new Date(b.slotEnd).toLocaleTimeString()}</div>
                        </td>
                        <td>
                          <span className={`badge ${statusBadgeClass(b.status)}`}>{b.status}</span>
                        </td>
                        <td>
                          {b.status === 'HOLD' ? (
                            <span className="badge badge-amber">{b.holdRemainingSeconds}s left</span>
                          ) : (
                            <span className="muted">—</span>
                          )}
                        </td>
                        <td>
                          <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                            {b.status === 'HOLD' && (
                              <button
                                className="btn btn-sm btn-primary"
                                onClick={async () => {
                                  await evgridApi.confirmBooking(b.id);
                                  showToast('success', 'Reservation hold confirmed');
                                  await refreshAll();
                                }}
                              >
                                <CheckCircle2 size={13} /> Confirm
                              </button>
                            )}
                            {b.status === 'CONFIRMED' && (
                              <button
                                className="btn btn-sm btn-blue"
                                onClick={async () => {
                                  const conn = allConnectors.find((c) => c.id === b.connectorId);
                                  if (conn) {
                                    await handleQuickStartSession(conn, b.id);
                                  }
                                }}
                              >
                                <Play size={13} /> Start Charge
                              </button>
                            )}
                            {(b.status === 'HOLD' || b.status === 'CONFIRMED') && (
                              <button
                                className="btn btn-sm btn-danger"
                                onClick={async () => {
                                  await evgridApi.cancelBooking(b.id);
                                  showToast('success', 'Booking cancelled & slot released');
                                  await refreshAll();
                                }}
                              >
                                Cancel
                              </button>
                            )}
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        )}

        {activeTab === 'sessions' && (
          <div style={{ display: 'grid', gap: 16 }}>
            <div className="card">
              <div className="card-header">
                <h2 className="card-title">
                  <Activity size={18} /> Live Charging Sessions, Idle Fees &amp; OCPP 2.0.1
                </h2>
                <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                  <button className="btn btn-sm btn-blue" onClick={() => void handleOcppDemo('BootNotification')}>
                    OCPP Boot
                  </button>
                  <button className="btn btn-sm btn-blue" onClick={() => void handleOcppDemo('Heartbeat')}>
                    OCPP Heartbeat
                  </button>
                  <button className="btn btn-sm btn-blue" onClick={() => void handleOcppDemo('MeterValues')}>
                    OCPP MeterValues
                  </button>
                  <button className="btn btn-sm" onClick={() => void refreshSessions()}>
                    <RefreshCw size={14} /> Refresh
                  </button>
                </div>
              </div>
              {sessions.length === 0 && (
                <p className="muted">No charging sessions yet. Click "Plug &amp; Charge" on any available connector or start from a confirmed booking.</p>
              )}
              <div style={{ display: 'grid', gap: 14 }}>
                {sessions.map((s) => (
                  <div key={s.id} className="connector-card" style={{ padding: 16 }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10 }}>
                      <div>
                        <strong>{s.stationName}</strong> &bull; {s.connectorCode} ({s.connectorType})
                        <div className="muted">
                          Driver: {s.userId} &bull; {s.vehicleModel}
                        </div>
                      </div>
                      <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap' }}>
                        <span className={`badge ${statusBadgeClass(s.status)}`}>{s.status}</span>
                        {s.status === 'CHARGING' && (
                          <button
                            className="btn btn-sm btn-amber"
                            onClick={async () => {
                              await evgridApi.pauseSession(s.id);
                              await refreshSessions();
                            }}
                          >
                            <Pause size={13} /> Pause
                          </button>
                        )}
                        {s.status === 'PAUSED' && (
                          <button
                            className="btn btn-sm btn-blue"
                            onClick={async () => {
                              await evgridApi.resumeSession(s.id);
                              await refreshSessions();
                            }}
                          >
                            <Play size={13} /> Resume
                          </button>
                        )}
                        {(s.status === 'CHARGING' || s.status === 'PAUSED') && (
                          <>
                            <button
                              className="btn btn-sm"
                              onClick={async () => {
                                await evgridApi.simulateIdle(s.id, 5);
                                showToast('success', '+5m idle overstay added');
                                await refreshSessions();
                              }}
                            >
                              +5m Idle Fee
                            </button>
                            <button
                              className="btn btn-sm btn-danger"
                              onClick={async () => {
                                await evgridApi.stopSession(s.id);
                                showToast('success', 'Session completed — invoice generated');
                                setActiveTab('payments');
                                await refreshAll();
                              }}
                            >
                              <Square size={13} /> Stop &amp; Bill
                            </button>
                          </>
                        )}
                      </div>
                    </div>

                    <div style={{ marginTop: 8 }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.8rem', marginBottom: 4 }}>
                        <span>Battery State of Charge (SoC): <strong>{s.socPercent.toFixed(1)}%</strong> (Target {s.targetSocPercent}%)</span>
                        <span>{s.energyDeliveredKwh.toFixed(2)} kWh delivered</span>
                      </div>
                      <div className="progress-track">
                        <div className="progress-fill" style={{ width: `${Math.min(100, s.socPercent)}%` }} />
                      </div>
                    </div>

                    <div className="grid-4" style={{ marginTop: 10 }}>
                      <div>
                        <div className="kpi-label">Live Power</div>
                        <strong>{s.currentPowerKw.toFixed(1)} kW</strong>
                      </div>
                      <div>
                        <div className="kpi-label">Voltage / Current</div>
                        <strong>{s.voltageV.toFixed(0)}V / {s.currentA.toFixed(1)}A</strong>
                      </div>
                      <div>
                        <div className="kpi-label">Battery Temp / Idle</div>
                        <strong>{s.batteryTempC.toFixed(1)} &deg;C &bull; {s.idleMinutes}m (${Number(s.idleFeeAmount).toFixed(2)})</strong>
                      </div>
                      <div>
                        <div className="kpi-label">Running Energy Cost</div>
                        <strong>${Number(s.runningCost).toFixed(2)} {s.currency}</strong>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            </div>

            {ocppLogs.length > 0 && (
              <div className="card">
                <div className="card-header">
                  <h2 className="card-title">Recent OCPP 2.0.1 Frames</h2>
                </div>
                <div className="station-list" style={{ maxHeight: 220 }}>
                  {ocppLogs.map((l) => (
                    <div key={l.messageId + l.timestamp} className="station-item" style={{ cursor: 'default' }}>
                      <strong>{l.chargePointCode} &bull; {l.action}</strong>
                      <div className="muted">Req: <code>{l.requestPayload}</code></div>
                      <div className="muted">Res: <code>{l.responseFrame}</code></div>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </div>
        )}

        {activeTab === 'payments' && (
          <div className="card">
            <div className="card-header">
              <div>
                <h2 className="card-title">
                  <CreditCard size={18} /> Billing Invoices &amp; Payment Gateway Sandbox
                </h2>
                <p className="muted" style={{ margin: '4px 0 0' }}>
                  Automatic invoice generation on session completion (Energy + Session Fee + Idle Fee + 8% Tax) via Transactional Outbox.
                </p>
              </div>
              <button className="btn btn-sm" onClick={() => void refreshPayments()}>
                <RefreshCw size={14} /> Refresh
              </button>
            </div>
            <div style={{ overflowX: 'auto' }}>
              <table className="table">
                <thead>
                  <tr>
                    <th>Invoice / Intent</th>
                    <th>Driver</th>
                    <th>Energy</th>
                    <th>Breakdown</th>
                    <th>Total</th>
                    <th>Status</th>
                    <th>Sandbox Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {payments.length === 0 && (
                    <tr>
                      <td colSpan={7} className="muted">No invoices yet. Stop an active charging session to generate an invoice automatically.</td>
                    </tr>
                  )}
                  {payments.map((p) => (
                    <tr key={p.id}>
                      <td>
                        <strong>{p.invoiceNumber}</strong>
                        <div className="muted">{p.gatewayIntentId}</div>
                      </td>
                      <td>{p.userId}</td>
                      <td>
                        {p.energyKwh.toFixed(2)} kWh
                        <div className="muted">@ ${Number(p.pricePerKwh).toFixed(2)}/kWh</div>
                      </td>
                      <td className="muted">
                        Energy ${Number(p.energyCost).toFixed(2)} + Fee ${Number(p.sessionFee).toFixed(2)}
                        {p.idleMinutes > 0 && <> + Idle ({p.idleMinutes}m) ${Number(p.idleFee).toFixed(2)}</>}
                        {' '}+ Tax ${Number(p.taxAmount).toFixed(2)}
                      </td>
                      <td>
                        <strong>${Number(p.totalAmount).toFixed(2)} {p.currency}</strong>
                      </td>
                      <td>
                        <span className={`badge ${statusBadgeClass(p.status)}`}>{p.status}</span>
                        {p.failureReason && <div className="muted" style={{ color: '#fca5a5' }}>{p.failureReason}</div>}
                      </td>
                      <td>
                        <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                          {(p.status === 'PENDING' || p.status === 'FAILED') && (
                            <>
                              <button
                                className="btn btn-sm btn-primary"
                                onClick={async () => {
                                  await evgridApi.capturePayment(p.id, 'tok_visa_4242');
                                  showToast('success', `Captured ${p.invoiceNumber} via Sandbox Visa`);
                                  await refreshAll();
                                }}
                              >
                                Pay (Visa Sandbox)
                              </button>
                              <button
                                className="btn btn-sm btn-danger"
                                onClick={async () => {
                                  await evgridApi.capturePayment(p.id, 'tok_decline_test');
                                  showToast('error', `Simulated card decline on ${p.invoiceNumber}`);
                                  await refreshAll();
                                }}
                              >
                                Test Decline
                              </button>
                            </>
                          )}
                          {p.status === 'CAPTURED' && (
                            <button
                              className="btn btn-sm btn-amber"
                              disabled={role !== 'OPERATOR'}
                              title={role !== 'OPERATOR' ? 'Requires ROLE_OPERATOR JWT' : 'Refund captured payment'}
                              onClick={async () => {
                                await evgridApi.refundPayment(p.id);
                                showToast('success', `Refunded ${p.invoiceNumber}`);
                                await refreshAll();
                              }}
                            >
                              Refund
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {activeTab === 'analytics' && (
          <div style={{ display: 'grid', gap: 20 }}>
            {role !== 'OPERATOR' && (
              <div className="card">
                <strong>Operator Analytics requires <code>ROLE_OPERATOR</code>.</strong>{' '}
                <span className="muted">Switch the JWT role selector in the top bar to <code>JWT: OPERATOR</code> to view fleet KPIs and Outbox status.</span>
              </div>
            )}

            {analytics && (
              <div className="grid-4">
                <div className="card">
                  <div className="kpi-label">Operational Stations</div>
                  <div className="kpi-value">
                    {analytics.operationalStations} / {analytics.totalStations}
                  </div>
                  <div className="muted">{analytics.maintenanceStations} in maintenance</div>
                </div>
                <div className="card">
                  <div className="kpi-label">Live Connector Utilization</div>
                  <div className="kpi-value">{analytics.utilizationPercent.toFixed(1)}%</div>
                  <div className="muted">
                    {analytics.chargingConnectors} charging &bull; {analytics.reservedConnectors} reserved
                  </div>
                </div>
                <div className="card">
                  <div className="kpi-label">Total Energy Delivered</div>
                  <div className="kpi-value">{analytics.sessions.totalEnergyDeliveredKwh.toFixed(2)} kWh</div>
                  <div className="muted">{analytics.sessions.totalSessions} total sessions</div>
                </div>
                <div className="card">
                  <div className="kpi-label">Captured Revenue</div>
                  <div className="kpi-value">${Number(analytics.totalCapturedRevenue).toFixed(2)}</div>
                  <div className="muted">
                    Pending: ${Number(analytics.payments.totalPendingAmount).toFixed(2)} &bull; Drop rate {analytics.cancellationOrExpiryRatePercent}%
                  </div>
                </div>
              </div>
            )}

            {outbox && (
              <div className="card">
                <div className="card-header">
                  <h2 className="card-title">Transactional Outbox Relay Status</h2>
                  <div style={{ display: 'flex', gap: 8 }}>
                    <span className="badge badge-green">{outbox.publishedCount} Published</span>
                    <span className="badge badge-amber">{outbox.pendingCount} Pending</span>
                    <span className="badge badge-red">{outbox.failedCount} Failed</span>
                  </div>
                </div>
              </div>
            )}

            <div className="grid-2">
              <div className="card">
                <div className="card-header">
                  <h2 className="card-title">
                    <BarChart3 size={17} /> Energy Delivered by Station
                  </h2>
                </div>
                {analytics?.sessions.stationBreakdown.length ? (
                  <div style={{ display: 'grid', gap: 12 }}>
                    {analytics.sessions.stationBreakdown.map((st) => {
                      const maxKwh = Math.max(
                        1,
                        ...analytics.sessions.stationBreakdown.map((x) => x.totalEnergyKwh)
                      );
                      return (
                        <div key={st.stationId}>
                          <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.84rem', marginBottom: 4 }}>
                            <span>{st.stationName} ({st.sessionCount} sessions)</span>
                            <strong>{st.totalEnergyKwh.toFixed(2)} kWh</strong>
                          </div>
                          <div className="progress-track">
                            <div className="progress-fill" style={{ width: `${(st.totalEnergyKwh / maxKwh) * 100}%` }} />
                          </div>
                        </div>
                      );
                    })}
                  </div>
                ) : (
                  <p className="muted">Run a charging session to see per-station energy delivery analytics.</p>
                )}
              </div>

              <div className="card">
                <div className="card-header">
                  <h2 className="card-title">
                    <Bell size={17} /> Real-Time Kafka / WebSocket Event Stream
                  </h2>
                </div>
                <div className="station-list" style={{ maxHeight: 320 }}>
                  {notifications.length === 0 && <p className="muted">No events recorded yet.</p>}
                  {notifications.map((n) => (
                    <div key={n.id} className="station-item" style={{ cursor: 'default' }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', gap: 8 }}>
                        <strong>{n.title}</strong>
                        <span className="badge badge-muted">{n.category}</span>
                      </div>
                      <div className="muted" style={{ marginTop: 4 }}>{n.message}</div>
                      <div className="muted" style={{ fontSize: '0.72rem', marginTop: 4 }}>
                        {new Date(n.createdAt).toLocaleTimeString()} &bull; {n.userId}
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            </div>
          </div>
        )}
      </main>

      {bookingModalConnector && (
        <div className="modal-backdrop" onClick={() => setBookingModalConnector(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <div className="card-header">
              <h2 className="card-title">Reserve {bookingModalConnector.code} ({bookingModalConnector.connectorType})</h2>
              <button className="btn btn-sm" onClick={() => setBookingModalConnector(null)}>Close</button>
            </div>
            <form className="form-grid" onSubmit={(e) => void handleCreateBooking(e)}>
              <div className="form-row">
                <label>Station</label>
                <input className="input" value={bookingModalConnector.stationName} disabled />
              </div>
              <div className="form-row">
                <label>Vehicle License Plate</label>
                <input className="input" value={vehiclePlate} onChange={(e) => setVehiclePlate(e.target.value)} required />
              </div>
              <div className="grid-2">
                <div className="form-row">
                  <label>Starts In (minutes)</label>
                  <input
                    className="input"
                    type="number"
                    min={0}
                    max={1440}
                    value={slotOffsetMin}
                    onChange={(e) => setSlotOffsetMin(Number(e.target.value))}
                  />
                </div>
                <div className="form-row">
                  <label>Slot Duration (minutes)</label>
                  <input
                    className="input"
                    type="number"
                    min={15}
                    max={240}
                    value={slotDurationMin}
                    onChange={(e) => setSlotDurationMin(Number(e.target.value))}
                  />
                </div>
              </div>
              <label style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: '0.85rem' }}>
                <input type="checkbox" checked={holdOnly} onChange={(e) => setHoldOnly(e.target.checked)} />
                Acquire Temporary Reservation Hold first (TTL lock)
              </label>
              {holdOnly && (
                <div className="form-row">
                  <label>Hold Expiry TTL (seconds)</label>
                  <input
                    className="input"
                    type="number"
                    min={15}
                    max={1800}
                    value={holdDurationSec}
                    onChange={(e) => setHoldDurationSec(Number(e.target.value))}
                  />
                </div>
              )}
              <button className="btn btn-primary" type="submit">
                {holdOnly ? 'Acquire Temporary Hold' : 'Confirm Slot Booking'}
              </button>
            </form>
          </div>
        </div>
      )}

      {showRegisterModal && (
        <div className="modal-backdrop" onClick={() => setShowRegisterModal(false)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <div className="card-header">
              <h2 className="card-title">Register Charging Station</h2>
              <button className="btn btn-sm" onClick={() => setShowRegisterModal(false)}>Close</button>
            </div>
            <form className="form-grid" onSubmit={(e) => void handleRegisterStation(e)}>
              <div className="form-row">
                <label>Station Name</label>
                <input className="input" value={newStation.name} onChange={(e) => setNewStation({ ...newStation, name: e.target.value })} required />
              </div>
              <div className="form-row">
                <label>Operator Name</label>
                <input className="input" value={newStation.operatorName} onChange={(e) => setNewStation({ ...newStation, operatorName: e.target.value })} required />
              </div>
              <div className="grid-2">
                <div className="form-row">
                  <label>Address</label>
                  <input className="input" value={newStation.address} onChange={(e) => setNewStation({ ...newStation, address: e.target.value })} required />
                </div>
                <div className="form-row">
                  <label>City</label>
                  <input className="input" value={newStation.city} onChange={(e) => setNewStation({ ...newStation, city: e.target.value })} required />
                </div>
              </div>
              <div className="grid-2">
                <div className="form-row">
                  <label>Latitude</label>
                  <input className="input" type="number" step="0.0001" value={newStation.latitude} onChange={(e) => setNewStation({ ...newStation, latitude: Number(e.target.value) })} required />
                </div>
                <div className="form-row">
                  <label>Longitude</label>
                  <input className="input" type="number" step="0.0001" value={newStation.longitude} onChange={(e) => setNewStation({ ...newStation, longitude: Number(e.target.value) })} required />
                </div>
              </div>
              <div className="grid-3">
                <div className="form-row">
                  <label>Connector Type</label>
                  <select className="select" value={newStation.connectorType} onChange={(e) => setNewStation({ ...newStation, connectorType: e.target.value as ConnectorType })}>
                    <option value="CCS2">CCS2</option>
                    <option value="NACS">NACS</option>
                    <option value="TYPE_2">TYPE_2</option>
                    <option value="CHADEMO">CHADEMO</option>
                    <option value="GBT_DC">GBT_DC</option>
                  </select>
                </div>
                <div className="form-row">
                  <label>Max Power (kW)</label>
                  <input className="input" type="number" value={newStation.maxPowerKw} onChange={(e) => setNewStation({ ...newStation, maxPowerKw: Number(e.target.value) })} required />
                </div>
                <div className="form-row">
                  <label>Tariff ($/kWh)</label>
                  <input className="input" type="number" step="0.01" value={newStation.pricePerKwh} onChange={(e) => setNewStation({ ...newStation, pricePerKwh: Number(e.target.value) })} required />
                </div>
              </div>
              <button className="btn btn-primary" type="submit">Register Station &amp; Connector</button>
            </form>
          </div>
        </div>
      )}

      {toast && (
        <div className={`toast ${toast.kind}`}>
          {toast.text}
        </div>
      )}
    </div>
  );
}
