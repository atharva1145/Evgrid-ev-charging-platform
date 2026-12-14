import L from 'leaflet';
import { useEffect, useRef } from 'react';
import type { StationView } from '../types';

interface StationMapProps {
  stations: StationView[];
  selectedStationId: string | null;
  onSelectStation: (station: StationView) => void;
  onMapCenterChange?: (lat: number, lng: number) => void;
}

export function StationMap({
  stations,
  selectedStationId,
  onSelectStation,
  onMapCenterChange,
}: StationMapProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<L.Map | null>(null);
  const markersLayerRef = useRef<L.LayerGroup | null>(null);

  useEffect(() => {
    if (!containerRef.current || mapRef.current) return;

    const map = L.map(containerRef.current, {
      center: [18.5204, 73.8567],
      zoom: 12,
      zoomControl: true,
    });

    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '&copy; OpenStreetMap contributors',
      maxZoom: 19,
    }).addTo(map);

    map.on('moveend', () => {
      if (onMapCenterChange) {
        const c = map.getCenter();
        onMapCenterChange(Number(c.lat.toFixed(4)), Number(c.lng.toFixed(4)));
      }
    });

    const layer = L.layerGroup().addTo(map);
    mapRef.current = map;
    markersLayerRef.current = layer;

    return () => {
      map.remove();
      mapRef.current = null;
      markersLayerRef.current = null;
    };
  }, [onMapCenterChange]);

  useEffect(() => {
    const map = mapRef.current;
    const layer = markersLayerRef.current;
    if (!map || !layer) return;

    layer.clearLayers();

    stations.forEach((station) => {
      const avail = station.availability.availableConnectors;
      const total = station.availability.totalConnectors;
      let fillColor = '#10b981'; // emerald operational available
      if (station.status !== 'OPERATIONAL') {
        fillColor = '#ef4444'; // red offline/maintenance
      } else if (avail === 0) {
        fillColor = '#f59e0b'; // amber full/busy
      }

      const isSelected = station.id === selectedStationId;

      const marker = L.circleMarker([station.latitude, station.longitude], {
        radius: isSelected ? 12 : 9,
        fillColor,
        color: isSelected ? '#ffffff' : '#0f172a',
        weight: isSelected ? 3 : 2,
        opacity: 1,
        fillOpacity: 0.92,
      });

      marker.bindTooltip(
        `<div style="font-family: Inter, system-ui, sans-serif; font-size: 12px;">
          <strong>${station.name}</strong><br/>
          ${station.status} &bull; ${avail}/${total} available
        </div>`,
        { direction: 'top', offset: [0, -6] }
      );

      marker.on('click', () => onSelectStation(station));
      marker.addTo(layer);
    });
  }, [stations, selectedStationId, onSelectStation]);

  return (
    <div className="map-wrapper">
      <div ref={containerRef} className="leaflet-container-box" />
      <div className="map-legend">
        <span><i className="dot dot-green" /> Available</span>
        <span><i className="dot dot-amber" /> Busy / Reserved</span>
        <span><i className="dot dot-red" /> Maintenance / Offline</span>
      </div>
    </div>
  );
}
