'use client';

import { useState, useEffect } from 'react';
import { MapPin, Navigation, DollarSign, Users, Calendar, ChevronRight } from 'lucide-react';
import { fetchDailyRoute, type ClientStop, type RouteData } from '@/lib/services/route.service';

export default function RutaPage() {
  const [routeData, setRouteData] = useState<RouteData | null>(null);
  const [loading, setLoading] = useState(true);
  const [selectedClient, setSelectedClient] = useState<ClientStop | null>(null);

  useEffect(() => {
    loadRoute();
  }, []);

  const loadRoute = async () => {
    try {
      setRouteData(await fetchDailyRoute());
    } catch (error) {
      console.error('Error fetching route:', error);
    } finally {
      setLoading(false);
    }
  };

  const openNavigation = (client: ClientStop) => {
    if (!client.location) return;
    const { latitude, longitude } = client.location;
    
    // Detectar si está en iOS para usar Apple Maps, sino Google Maps/Waze
    const isIOS = /iPad|iPhone|iPod/.test(navigator.userAgent);
    
    if (isIOS) {
      // Apple Maps
      window.open(`maps://maps.google.com/maps?daddr=${latitude},${longitude}&ll=`);
    } else {
      // Intentar abrir Waze primero, si no Google Maps
      const wazeUrl = `https://waze.com/ul?ll=${latitude},${longitude}&navigate=yes`;
      const googleMapsUrl = `https://www.google.com/maps/dir/?api=1&destination=${latitude},${longitude}`;
      
      // Intentar Waze
      window.open(wazeUrl, '_blank');
      
      // Fallback a Google Maps después de 1 segundo
      setTimeout(() => {
        window.open(googleMapsUrl, '_blank');
      }, 1000);
    }
  };

  const getStatusBadge = (status: string) => {
    const badges = {
      'AL_CORRIENTE': 'bg-green-100 text-green-800',
      'ATRASADO': 'bg-red-100 text-red-800',
      'MUY_ATRASADO': 'bg-red-600 text-white'
    };
    
    const labels = {
      'AL_CORRIENTE': 'AL CORRIENTE',
      'ATRASADO': 'ATRASADO',
      'MUY_ATRASADO': 'MUY ATRASADO'
    };
    
    return (
      <span className={`px-3 py-1 rounded-full text-xs font-semibold ${badges[status as keyof typeof badges]}`}>
        {labels[status as keyof typeof labels]}
      </span>
    );
  };

  const formatDate = (dateStr: string) => {
    const date = new Date(dateStr);
    const days = ['Domingo', 'Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado'];
    const months = ['Enero', 'Febrero', 'Marzo', 'Abril', 'Mayo', 'Junio', 'Julio', 'Agosto', 'Septiembre', 'Octubre', 'Noviembre', 'Diciembre'];
    
    return `${days[date.getDay()]}, ${date.getDate()} De ${months[date.getMonth()]}`;
  };

  if (loading) {
    return (
      <div className="min-h-screen bg-gray-50 flex items-center justify-center">
        <div className="text-center">
          <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-blue-600 mx-auto"></div>
          <p className="mt-4 text-gray-600">Cargando ruta...</p>
        </div>
      </div>
    );
  }

  if (!routeData) {
    return (
      <div className="min-h-screen bg-gray-50 flex items-center justify-center p-4">
        <div className="bg-white rounded-lg shadow-lg p-6 text-center">
          <p className="text-gray-600">No se pudo cargar la ruta del día</p>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-[#F8FAFC] pb-20">
      {/* Header */}
      <div className="bg-[#0B2B48] text-white p-6 shadow-sm">
        <div className="flex items-center justify-between mb-3">
          <h1 className="text-2xl font-bold">Hola, {(() => { try { return JSON.parse(localStorage.getItem('user') || '{}').fullName; } catch { return null; } })() || 'Cobrador'}</h1>
          <span className="rounded-full bg-[#E6A65D] px-3 py-1 text-xs font-bold text-[#0B2B48]">AFICO</span>
        </div>
        
        <div className="flex items-center text-slate-300 mb-4">
          <Calendar className="w-4 h-4 mr-2 text-[#E6A65D]" />
          <span className="text-sm">{formatDate(routeData.date)}</span>
        </div>
        
        <h2 className="text-lg font-semibold mb-3">Ruta del Día</h2>
        
        {/* Stats Cards */}
        <div className="grid grid-cols-2 gap-3">
          <div className="bg-white/10 backdrop-blur rounded-lg p-4 border border-white/10">
            <div className="flex items-center text-slate-200 mb-1">
              <DollarSign className="w-4 h-4 mr-1 text-[#E6A65D]" />
              <span className="text-xs">POR COBRAR HOY</span>
            </div>
            <div className="text-2xl font-bold">${routeData.totalToCollect.toLocaleString('es-MX', { minimumFractionDigits: 2 })}</div>
          </div>
          
          <div className="bg-white/10 backdrop-blur rounded-lg p-4 border border-white/10">
            <div className="flex items-center text-slate-200 mb-1">
              <Users className="w-4 h-4 mr-1 text-[#E6A65D]" />
              <span className="text-xs">CLIENTES</span>
            </div>
            <div className="text-2xl font-bold">
              {routeData.totalClients}
              {routeData.overdueClients > 0 && (
                <span className="text-sm text-rose-300 ml-2">
                  ({routeData.overdueClients} atrasados)
                </span>
              )}
            </div>
          </div>
        </div>
      </div>

      {/* Client List */}
      <div className="p-4 space-y-3">
        {routeData.clients.map((client) => (
          <div key={`${client.id}-${client.loanId}`} className="bg-white rounded-lg border border-slate-200 shadow-sm p-4">
            {/* Client Header */}
            <div className="flex items-start justify-between mb-3">
              <div className="flex-1">
                <h3 className="text-lg font-semibold text-gray-900 mb-1">
                  {client.clientName}
                </h3>
                <div className="flex items-center text-sm text-gray-600 mb-1">
                  <MapPin className="w-4 h-4 mr-1" />
                  <span>{client.address}</span>
                </div>
                <div className="flex items-center text-sm text-gray-600">
                  <span className="mr-1"></span>
                  <a href={`tel:${client.phone}`} className="text-blue-600 hover:underline">
                    {client.phone}
                  </a>
                </div>
              </div>
              
              <div>
                {getStatusBadge(client.status)}
              </div>
            </div>

            {/* Amount */}
            <div className="mb-3 pb-3 border-b border-gray-200">
              <div className="text-xs text-gray-500 mb-1">MONTO A COBRAR</div>
              <div className="text-2xl font-bold text-gray-900">
                ${client.amountToCollect.toFixed(2)}
              </div>
              {client.daysOverdue > 0 && (
                <div className="text-xs text-red-600 mt-1">
                  {client.daysOverdue} días de atraso
                </div>
              )}
            </div>

            {/* Action Buttons */}
            <div className="flex flex-col gap-3 sm:flex-row [&>button]:flex-1">
              {client.location && (
                <button
                  onClick={() => openNavigation(client)}
                  className="flex items-center justify-center px-4 py-3 bg-blue-900 text-white rounded-lg hover:bg-blue-800 transition-colors font-medium"
                >
                  <Navigation className="w-4 h-4 mr-2" />
                  Ubicación
                </button>
              )}
              
              <button
                onClick={() => setSelectedClient(client)}
                className="flex items-center justify-center px-4 py-3 bg-orange-400 text-white rounded-lg hover:bg-orange-500 transition-colors font-medium"
              >
                <ChevronRight className="w-4 h-4 mr-2" />
                Registrar
              </button>
            </div>
          </div>
        ))}
      </div>

      {/* Modal para registrar pago */}
      {selectedClient && (
        <div className="fixed inset-0 bg-black/50 flex items-center justify-center p-4 z-50">
          <div className="bg-white rounded-lg shadow-xl max-w-md w-full p-6">
            <h3 className="text-xl font-bold mb-4">Registrar Pago</h3>
            <p className="text-gray-600 mb-4">
              Cliente: <span className="font-semibold">{selectedClient.clientName}</span>
            </p>
            <p className="text-gray-600 mb-6">
              Monto: <span className="font-semibold text-green-600">${selectedClient.amountToCollect.toFixed(2)}</span>
            </p>
            
            <div className="space-y-3">
              <button
                onClick={() => {
                  // Redirigir a página de escaneo QR
                  const query = new URLSearchParams({
                    clientId: selectedClient.id,
                    loanId: selectedClient.loanId,
                    amount: String(selectedClient.amountToCollect),
                  });
                  if (selectedClient.location) {
                    query.set('clientLat', String(selectedClient.location.latitude));
                    query.set('clientLng', String(selectedClient.location.longitude));
                  }
                  window.location.href = `/scan-qr?${query.toString()}`;
                }}
                className="w-full py-3 bg-blue-600 text-white rounded-lg hover:bg-blue-700 font-medium"
              >
                Escanear QR del Cliente
              </button>
              
              <button
                onClick={() => setSelectedClient(null)}
                className="w-full py-3 bg-gray-200 text-gray-700 rounded-lg hover:bg-gray-300 font-medium"
              >
                Cancelar
              </button>
            </div>
            
            <div className="mt-4 p-3 bg-blue-50 rounded-lg text-xs text-blue-800">
              <strong>Instrucciones:</strong><br/>
              1. Pide al cliente que muestre su código QR<br/>
              2. Escanea el código con la cámara<br/>
              3. El sistema validará tu ubicación automáticamente
            </div>
          </div>
        </div>
      )}

      {/* Bottom Navigation */}
      <div className="fixed bottom-0 left-0 right-0 bg-white border-t border-gray-200 px-6 py-3">
        <div className="grid grid-cols-4 gap-2">
          <button className="flex flex-col items-center py-2">
            <MapPin className="w-6 h-6 text-blue-600" />
            <span className="text-xs font-semibold text-blue-600 mt-1">Ruta</span>
          </button>
          
          <button className="flex flex-col items-center py-2">
            <Navigation className="w-6 h-6 text-gray-400" />
            <span className="text-xs text-gray-400 mt-1">Mapa</span>
          </button>
          
          <button className="flex flex-col items-center py-2">
            <DollarSign className="w-6 h-6 text-gray-400" />
            <span className="text-xs text-gray-400 mt-1">Cierre</span>
          </button>
          
          <button className="flex flex-col items-center py-2">
            <Users className="w-6 h-6 text-gray-400" />
            <span className="text-xs text-gray-400 mt-1">Perfil</span>
          </button>
        </div>
      </div>
    </div>
  );
}
