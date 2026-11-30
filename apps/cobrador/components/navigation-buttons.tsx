'use client';

import { MapPin, Navigation2 } from 'lucide-react';
import { Button } from '@/components/ui/button';

interface NavigationButtonsProps {
    lat: number;
    lng: number;
    clientName?: string;
}

/**
 * NavigationButtons Component
 * 
 * Renders two large navigation buttons for field collectors:
 * 1. Waze - Real-time traffic navigation
 * 2. Google Maps - Alternative navigation
 * 
 * RF-02: Field collectors navigate to client locations
 * Opens native apps (or web) on mobile devices
 */
export function NavigationButtons({ lat, lng, clientName = 'Cliente' }: NavigationButtonsProps) {
    const wazeUrl = `https://waze.com/ul?ll=${lat},${lng}&navigate=yes`;
    const googleMapsUrl = `https://www.google.com/maps/search/?api=1&query=${lat},${lng}`;

    return (
        <div className="w-full space-y-3">
            {/* Header */}
            <div className="flex items-center gap-2 mb-4">
                <Navigation2 className="w-5 h-5 text-blue-600" />
                <h3 className="text-lg font-semibold text-gray-900">
                    Navegar hacia {clientName}
                </h3>
            </div>

            {/* Navigation Buttons Container */}
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                {/* Waze Button */}
                <a href={wazeUrl} target="_blank" rel="noopener noreferrer" className="w-full block">
                    <Button
                        variant="default"
                        size="lg"
                        className="w-full h-14 text-base font-semibold bg-blue-600 hover:bg-blue-700 text-white flex items-center justify-center gap-2"
                    >
                        <MapPin className="w-5 h-5" />
                        <span>Waze</span>
                    </Button>
                </a>

                {/* Google Maps Button */}
                <a href={googleMapsUrl} target="_blank" rel="noopener noreferrer" className="w-full block">
                    <Button
                        variant="outline"
                        size="lg"
                        className="w-full h-14 text-base font-semibold flex items-center justify-center gap-2 border-2 border-gray-300 hover:border-red-500 hover:text-red-600"
                    >
                        <MapPin className="w-5 h-5" />
                        <span>Google Maps</span>
                    </Button>
                </a>
            </div>

            {/* Coordinates Display */}
            <div className="bg-gray-50 rounded-lg p-3 mt-4">
                <p className="text-xs text-gray-600 font-mono">
                    📍 {lat.toFixed(6)}, {lng.toFixed(6)}
                </p>
            </div>
        </div>
    );
}
