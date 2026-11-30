"use client";

import { useEffect, useState } from "react";
import { MapContainer, TileLayer, Marker, Popup } from "react-leaflet";
import { Client } from "@stomp/stompjs";
import L from "leaflet";
import { envConfig } from "@/lib/config/env.config";
import "leaflet/dist/leaflet.css";

const iconMoto = L.divIcon({
  html: `<div style="background-color: white; border-radius: 50%; padding: 5px; border: 2px solid #3b82f6; width: 30px; height: 30px; display: flex; align-items: center; justify-content: center; font-size: 20px;"></div>`,
  className: "custom-marker",
  iconSize: [30, 30],
  iconAnchor: [15, 15],
});

interface CollectorLocation {
  collectorId: string;
  lat: number;
  lng: number;
  timestamp: string;
}

export default function LiveMap() {
  const [collectors, setCollectors] = useState<Record<string, CollectorLocation>>({});
  const center: [number, number] = [20.967, -89.592];

  useEffect(() => {
    const client = new Client({
      brokerURL: envConfig.gpsWsUrl,
      onConnect: () => {
        console.log("Connected to WebSocket");
        client.subscribe("/topic/live-tracking", (message) => {
          if (message.body) {
            const newLocation: CollectorLocation = JSON.parse(message.body);
            setCollectors((prev) => ({
              ...prev,
              [newLocation.collectorId]: newLocation,
            }));
          }
        });
      },
      onStompError: (frame) => {
        console.error("Broker error: " + frame.headers["message"]);
      },
    });

    client.activate();

    return () => {
      client.deactivate();
    };
  }, []);

  return (
    <div className="h-[600px] w-full rounded-xl overflow-hidden shadow-lg border relative z-0">
      <MapContainer center={center} zoom={13} style={{ height: "100%", width: "100%" }}>
        <TileLayer
          attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OSM</a>'
          url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
        />
        {Object.values(collectors).map((c) => (
          <Marker key={c.collectorId} position={[c.lat, c.lng]} icon={iconMoto}>
            <Popup>
              <strong>ID: {c.collectorId}</strong> <br />
              Última act: {new Date(c.timestamp).toLocaleTimeString()}
            </Popup>
          </Marker>
        ))}
      </MapContainer>
    </div>
  );
}
