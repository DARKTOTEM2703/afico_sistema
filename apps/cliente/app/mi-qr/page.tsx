'use client';

import { useEffect, useState } from 'react';
import { QRCodeSVG } from 'qrcode.react';
import { Download, RefreshCw, Clock } from 'lucide-react';
import { clientService } from '@/lib/services/client.service';
import { loanService } from '@/lib/services/loan.service';

const QR_VALIDITY_MS = 24 * 60 * 60 * 1000;

interface ClientQRData {
    qrCode: string;
    expiresAt: string;
}

export default function MiQRPage() {
    const [qrData, setQrData] = useState<ClientQRData | null>(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const [timeRemaining, setTimeRemaining] = useState<string>('');

    useEffect(() => {
        fetchQRCode();
    }, []);

    useEffect(() => {
        if (qrData) {
            const interval = setInterval(() => {
                updateTimeRemaining();
            }, 1000);

            return () => clearInterval(interval);
        }
    }, [qrData]);

    // El QR se arma en el navegador con IDs reales; el endpoint de generacion
    // en backend aun no existe. La validez de 24 h es solo informativa.
    const fetchQRCode = async () => {
        try {
            setLoading(true);
            setError(null);

            const token =
                new URLSearchParams(window.location.search).get('token') ??
                localStorage.getItem('magic_token');
            if (!token) {
                setError('Abre este enlace desde tu acceso personal (magic link).');
                return;
            }

            const client = await clientService.getClientByMagicLink(token);
            const loans = await loanService.getLoansByMagicLink(token);
            const loan = loans.find((l) => l.status === 'ACTIVE') ?? loans[0];
            if (!loan) {
                setError('No tienes un prestamo activo para generar el codigo.');
                return;
            }

            setQrData({
                qrCode: JSON.stringify({ clientId: client.id, loanId: loan.id }),
                expiresAt: new Date(Date.now() + QR_VALIDITY_MS).toISOString(),
            });
        } catch (err) {
            console.error('Error generando QR:', err);
            setError('Error de conexión. Intenta de nuevo.');
        } finally {
            setLoading(false);
        }
    };

    const updateTimeRemaining = () => {
        if (!qrData) return;

        const now = new Date();
        const expires = new Date(qrData.expiresAt);
        const diff = expires.getTime() - now.getTime();

        if (diff <= 0) {
            setTimeRemaining('Expirado');
            return;
        }

        const hours = Math.floor(diff / (1000 * 60 * 60));
        const minutes = Math.floor((diff % (1000 * 60 * 60)) / (1000 * 60));
        const seconds = Math.floor((diff % (1000 * 60)) / 1000);

        setTimeRemaining(`${hours}h ${minutes}m ${seconds}s`);
    };

    const downloadQR = () => {
        const svg = document.getElementById('qr-code-svg');
        if (!svg) return;

        const svgData = new XMLSerializer().serializeToString(svg);
        const canvas = document.createElement('canvas');
        const ctx = canvas.getContext('2d');
        const img = new Image();

        img.onload = () => {
            canvas.width = img.width;
            canvas.height = img.height;
            ctx?.drawImage(img, 0, 0);

            const pngFile = canvas.toDataURL('image/png');
            const downloadLink = document.createElement('a');
            downloadLink.href = pngFile;
            downloadLink.download = 'mi-codigo-qr.png';
            downloadLink.click();
        };

        img.src = 'data:image/svg+xml;base64,' + btoa(svgData);
    };

    if (loading) {
        return (
            <div className="min-h-screen bg-gradient-to-b from-blue-50 to-white flex items-center justify-center p-4">
                <div className="text-center">
                    <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-blue-600 mx-auto mb-4"></div>
                    <p className="text-gray-600">Generando tu código QR...</p>
                </div>
            </div>
        );
    }

    if (error) {
        return (
            <div className="min-h-screen bg-gradient-to-b from-blue-50 to-white flex items-center justify-center p-4">
                <div className="bg-white rounded-lg shadow-lg p-6 max-w-md text-center">
                    <div className="text-red-500 text-5xl mb-4"></div>
                    <h2 className="text-xl font-bold text-gray-900 mb-2">Error</h2>
                    <p className="text-gray-600 mb-4">{error}</p>
                    <button
                        onClick={fetchQRCode}
                        className="px-6 py-3 bg-blue-600 text-white rounded-lg hover:bg-blue-700 font-medium"
                    >
                        Reintentar
                    </button>
                </div>
            </div>
        );
    }

    if (!qrData) return null;

    return (
        <div className="min-h-screen bg-gradient-to-b from-blue-50 to-white p-4">
            <div className="max-w-md mx-auto pt-8">
                {/* Header */}
                <div className="text-center mb-8">
                    <h1 className="text-3xl font-bold text-gray-900 mb-2">Mi Código QR</h1>
                    <p className="text-gray-600">Muestra este código al cobrador para registrar tu pago</p>
                </div>

                {/* QR Code Card */}
                <div className="bg-white rounded-2xl shadow-xl p-8 mb-6">
                    {/* QR Code */}
                    <div className="flex justify-center mb-6">
                        <div className="bg-white p-6 rounded-xl shadow-inner">
                            <QRCodeSVG
                                id="qr-code-svg"
                                value={qrData.qrCode}
                                size={256}
                                level="H"
                                includeMargin={true}
                            />
                        </div>
                    </div>

                    {/* QR Code Text */}
                    <div className="text-center mb-6">
                        <p className="text-xs text-gray-500 mb-2">CÓDIGO</p>
                        <p className="font-mono text-sm text-gray-700 bg-gray-50 p-3 rounded-lg break-all">
                            {qrData.qrCode}
                        </p>
                    </div>

                    {/* Expiration Time */}
                    <div className="flex items-center justify-center text-sm text-gray-600 mb-6 bg-blue-50 p-4 rounded-lg">
                        <Clock className="w-5 h-5 mr-2 text-blue-600" />
                        <span>
                            Válido por: <span className="font-bold text-blue-600">{timeRemaining}</span>
                        </span>
                    </div>

                    {/* Action Buttons */}
                    <div className="space-y-3">
                        <button
                            onClick={downloadQR}
                            className="w-full flex items-center justify-center px-6 py-3 bg-blue-600 text-white rounded-lg hover:bg-blue-700 font-medium transition-colors"
                        >
                            <Download className="w-5 h-5 mr-2" />
                            Descargar Código QR
                        </button>

                        <button
                            onClick={fetchQRCode}
                            className="w-full flex items-center justify-center px-6 py-3 bg-gray-100 text-gray-700 rounded-lg hover:bg-gray-200 font-medium transition-colors"
                        >
                            <RefreshCw className="w-5 h-5 mr-2" />
                            Generar Nuevo Código
                        </button>
                    </div>
                </div>

                {/* Instructions */}
                <div className="bg-blue-50 rounded-xl p-6">
                    <h3 className="font-semibold text-blue-900 mb-3">Instrucciones:</h3>
                    <ol className="space-y-2 text-sm text-blue-800">
                        <li className="flex">
                            <span className="font-bold mr-2">1.</span>
                            <span>Cuando llegue el cobrador, muéstrale este código QR</span>
                        </li>
                        <li className="flex">
                            <span className="font-bold mr-2">2.</span>
                            <span>El cobrador escaneará el código con su dispositivo</span>
                        </li>
                        <li className="flex">
                            <span className="font-bold mr-2">3.</span>
                            <span>El sistema validará automáticamente tu identidad y ubicación</span>
                        </li>
                        <li className="flex">
                            <span className="font-bold mr-2">4.</span>
                            <span>Recibirás una confirmación del pago registrado</span>
                        </li>
                    </ol>
                </div>

                {/* Security Notice */}
                <div className="mt-6 bg-orange-50 border border-orange-200 rounded-lg p-4">
                    <div className="flex items-start">
                        <span className="text-2xl mr-3"></span>
                        <div>
                            <p className="font-semibold text-orange-900 mb-1">Aviso de Seguridad</p>
                            <p className="text-sm text-orange-800">
                                Este código QR identifica tu préstamo.
                                No lo compartas con nadie más que con tu cobrador autorizado.
                            </p>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    );
}
