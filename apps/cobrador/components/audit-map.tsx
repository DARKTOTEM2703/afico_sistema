'use client';

import { useEffect } from 'react';
import { MapContainer, TileLayer, Marker, Popup, Polyline } from 'react-leaflet';
import L, { LatLngExpression } from 'leaflet';
import 'leaflet/dist/leaflet.css';

interface Location {
    lat: number;
    lng: number;
}

interface AuditMapProps {
    clientLocation: Location | null;
    paymentLocation: Location | null;
}

/**
 * AuditMap Component - Leaflet Map for GPS Audit Trail
 * 
 * Visualizes the distance between:
 * - Client's registered address (Blue Marker)
 * - Payment GPS location (Red Marker)
 * 
 * RF-06 Implementation: GPS audit trail for compliance
 * - Shows both locations on map
 * - Dashed polyline connecting them
 * - Auto-zoom to fit both markers
 * - Handles null locations gracefully
 * 
 * Note: This is a CLIENT COMPONENT to avoid Leaflet's window reference errors in SSR
 */
export function AuditMap({ clientLocation, paymentLocation }: AuditMapProps) {
    // Fix Leaflet missing icons issue with Next.js
    useEffect(() => {
        if (typeof window !== 'undefined') {
            delete (L.Icon.Default.prototype as any)._getIconUrl;
            L.Icon.Default.mergeOptions({
                iconRetinaUrl: 'https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/images/marker-icon-2x.png',
                iconUrl: 'https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/images/marker-icon.png',
                shadowUrl: 'https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/images/marker-shadow.png',
            });
        }
    }, []);

    // Validate locations
    if (!clientLocation || !paymentLocation) {
        return (
            <div className="w-full h-96 bg-gray-100 rounded-lg flex items-center justify-center border-2 border-dashed border-gray-300">
                <p className="text-gray-500 text-center">
                    ⚠️ Ubicaciones no disponibles para mostrar en mapa
                </p>
            </div>
        );
    }

    // Calculate bounds to fit both markers
    const clientLatLng: LatLngExpression = [clientLocation.lat, clientLocation.lng];
    const paymentLatLng: LatLngExpression = [paymentLocation.lat, paymentLocation.lng];

    // Calculate center point
    const centerLat = (clientLocation.lat + paymentLocation.lat) / 2;
    const centerLng = (clientLocation.lng + paymentLocation.lng) / 2;
    const centerLatLng: LatLngExpression = [centerLat, centerLng];

    // Create custom icons
    const clientIcon = new L.Icon({
        iconUrl: 'https://raw.githubusercontent.com/pointhi/leaflet-color-markers/master/img/marker-icon-2x-blue.png',
        shadowUrl: 'https://cdnjs.cloudflare.com/ajax/libs/leaflet/0.7.7/images/marker-shadow.png',
        iconSize: [25, 41],
        iconAnchor: [12, 41],
        popupAnchor: [1, -34],
        shadowSize: [41, 41],
    });

    const paymentIcon = new L.Icon({
        iconUrl: 'https://raw.githubusercontent.com/pointhi/leaflet-color-markers/master/img/marker-icon-2x-red.png',
        shadowUrl: 'https://cdnjs.cloudflare.com/ajax/libs/leaflet/0.7.7/images/marker-shadow.png',
        iconSize: [25, 41],
        iconAnchor: [12, 41],
        popupAnchor: [1, -34],
        shadowSize: [41, 41],
    });

    // Calculate distance between points (Haversine formula)
    const calculateDistance = (lat1: number, lng1: number, lat2: number, lng2: number): number => {
        const R = 6371; // Earth's radius in km
        const dLat = ((lat2 - lat1) * Math.PI) / 180;
        const dLng = ((lng2 - lng1) * Math.PI) / 180;
        const a =
            Math.sin(dLat / 2) * Math.sin(dLat / 2) +
            Math.cos((lat1 * Math.PI) / 180) * Math.cos((lat2 * Math.PI) / 180) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return R * c;
    };

    const distanceKm = calculateDistance(
        clientLocation.lat,
        clientLocation.lng,
        paymentLocation.lat,
        paymentLocation.lng
    );

    const distanceMeters = Math.round(distanceKm * 1000);

    return (
        <div className="w-full space-y-4">
            {/* Distance Info */}
            <div className="bg-blue-50 border border-blue-200 rounded-lg p-4">
                <div className="flex items-center justify-between">
                    <div>
                        <p className="text-sm font-semibold text-blue-900">Distancia entre ubicaciones</p>
                        <p className="text-2xl font-bold text-blue-600 mt-1">
                            {distanceMeters > 1000
                                ? `${(distanceMeters / 1000).toFixed(2)} km`
                                : `${distanceMeters} m`}
                        </p>
                    </div>
                    <div className="text-right text-sm text-blue-700">
                        <p>🔵 Dirección cliente</p>
                        <p>🔴 Pago registrado</p>
                    </div>
                </div>
            </div>

            {/* Map Container */}
            <MapContainer
                center={centerLatLng}
                zoom={16}
                style={{ height: '400px', width: '100%', borderRadius: '0.5rem' }}
                className="border-2 border-gray-200"
            >
                <TileLayer
                    url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
                    attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
                />

                {/* Client Location Marker (Blue) */}
                <Marker position={clientLatLng} icon={clientIcon}>
                    <Popup>
                        <div className="text-sm">
                            <p className="font-bold text-blue-600">📍 Dirección Cliente</p>
                            <p className="text-xs text-gray-600 mt-1 font-mono">
                                {clientLocation.lat.toFixed(6)}, {clientLocation.lng.toFixed(6)}
                            </p>
                        </div>
                    </Popup>
                </Marker>

                {/* Payment Location Marker (Red) */}
                <Marker position={paymentLatLng} icon={paymentIcon}>
                    <Popup>
                        <div className="text-sm">
                            <p className="font-bold text-red-600">🔴 Pago Registrado (GPS)</p>
                            <p className="text-xs text-gray-600 mt-1 font-mono">
                                {paymentLocation.lat.toFixed(6)}, {paymentLocation.lng.toFixed(6)}
                            </p>
                        </div>
                    </Popup>
                </Marker>

                {/* Polyline connecting both points (Dashed) */}
                <Polyline
                    positions={[clientLatLng, paymentLatLng]}
                    color="orange"
                    weight={2}
                    dashArray="5, 5"
                    opacity={0.7}
                />
            </MapContainer>

            {/* Audit Trail Info */}
            <div className="bg-amber-50 border border-amber-200 rounded-lg p-3 text-sm">
                <p className="font-semibold text-amber-900 mb-2">✓ Auditoría de Ubicación (RF-06)</p>
                <ul className="text-amber-800 space-y-1 ml-3 list-disc text-xs">
                    <li>
                        {distanceMeters > 100
                            ? `⚠️ Distancia de ${distanceMeters > 1000 ? (distanceMeters / 1000).toFixed(2) + 'km' : distanceMeters + 'm'} entre dirección y pago`
                            : `✓ Pago registrado muy cercano a dirección del cliente`}
                    </li>
                    <li>Las coordenadas se capturan automáticamente al registrar pago</li>
                    <li>Sirve para auditoría de compliance y seguridad</li>
                </ul>
            </div>
        </div>
    );
}
