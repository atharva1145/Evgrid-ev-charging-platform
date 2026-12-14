import { Client } from '@stomp/stompjs';
import { useEffect, useRef, useState } from 'react';
import type { NotificationItem, TelemetryEvent } from './types';

interface WebSocketCallbacks {
  onTelemetry: (event: TelemetryEvent) => void;
  onStationUpdate: () => void;
  onBookingUpdate: () => void;
  onSessionLifecycle: () => void;
  onPaymentUpdate: () => void;
  onNotification: (item: NotificationItem) => void;
}

export function useEvGridWebSocket(callbacks: WebSocketCallbacks) {
  const [connected, setConnected] = useState(false);
  const cbRef = useRef(callbacks);
  cbRef.current = callbacks;

  useEffect(() => {
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    const brokerURL = `${protocol}//${window.location.host}/ws`;

    const client = new Client({
      brokerURL,
      reconnectDelay: 3000,
      onConnect: () => {
        setConnected(true);
        client.subscribe('/topic/telemetry', (msg) => {
          try {
            cbRef.current.onTelemetry(JSON.parse(msg.body) as TelemetryEvent);
          } catch {
            // ignore
          }
        });
        client.subscribe('/topic/stations', () => cbRef.current.onStationUpdate());
        client.subscribe('/topic/bookings', () => cbRef.current.onBookingUpdate());
        client.subscribe('/topic/sessions', () => cbRef.current.onSessionLifecycle());
        client.subscribe('/topic/payments', () => cbRef.current.onPaymentUpdate());
        client.subscribe('/topic/notifications', (msg) => {
          try {
            cbRef.current.onNotification(JSON.parse(msg.body) as NotificationItem);
          } catch {
            // ignore
          }
        });
      },
      onDisconnect: () => setConnected(false),
      onWebSocketClose: () => setConnected(false),
    });

    client.activate();
    return () => {
      void client.deactivate();
    };
  }, []);

  return connected;
}
