'use client';

import { useState, useEffect } from 'react';
import apiService from '@/lib/services/api.service';
import { DollarSign, CheckCircle, MapPin, Calendar, User, FileText, Image } from 'lucide-react';

interface Payment {
    id: number;
    paymentCode: string;
    amount: number;
    paymentMethod: string;
    paymentDate: string;
    clientName: string;
    loanCode: string;
    collectorName: string;
    qrValidated: boolean;
    gpsValidated: boolean;
    distanceMeters: number;
    receiptImageUrl: string | null;
    notes: string | null;
    status: string;
}

interface PaymentApi {
    id: number;
    paymentCode: string;
    amount: number;
    paymentMethod: string;
    paymentDate: string;
    clientName: string | null;
    loanCode: string | null;
    collectorName: string | null;
    gpsValidated: boolean | null;
    qrValidated: boolean | null;
    distanceMeters: number | null;
    status: string;
}

type Range = 'today' | '7d' | '30d';

const RANGES: { key: Range; label: string; days: number }[] = [
    { key: 'today', label: 'Hoy', days: 0 },
    { key: '7d', label: '7 días', days: 7 },
    { key: '30d', label: '30 días', days: 30 },
];

function isoDate(d: Date): string {
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

function toPayment(p: PaymentApi): Payment {
    return {
        id: p.id,
        paymentCode: p.paymentCode,
        amount: p.amount,
        paymentMethod: p.paymentMethod,
        paymentDate: p.paymentDate,
        clientName: p.clientName ?? '-',
        loanCode: p.loanCode ?? '-',
        collectorName: p.collectorName ?? '-',
        qrValidated: !!p.qrValidated,
        gpsValidated: !!p.gpsValidated,
        distanceMeters: p.distanceMeters ?? 0,
        receiptImageUrl: null,
        notes: null,
        status: p.status,
    };
}

export default function PaymentsPage() {
    const [payments, setPayments] = useState<Payment[]>([]);
    const [loading, setLoading] = useState(true);
    const [searchTerm, setSearchTerm] = useState('');
    const [range, setRange] = useState<Range>('today');

    useEffect(() => {
        fetchPayments();
    }, [range]);

    // Backend: GET /payments?from&to (ADMIN/GERENTE/OPERADOR)
    const fetchPayments = async () => {
        try {
            setLoading(true);
            const days = RANGES.find((r) => r.key === range)?.days ?? 0;
            const to = new Date();
            const from = new Date();
            from.setDate(from.getDate() - days);
            const data = await apiService.get<PaymentApi[]>(
                `/payments?from=${isoDate(from)}&to=${isoDate(to)}&limit=500`
            );
            setPayments((data || []).map(toPayment));
        } catch (error) {
            console.error('Error fetching payments:', error);
            setPayments([]);
        } finally {
            setLoading(false);
        }
    };

    const filteredPayments = payments.filter(payment =>
        payment.clientName.toLowerCase().includes(searchTerm.toLowerCase()) ||
        payment.paymentCode.toLowerCase().includes(searchTerm.toLowerCase()) ||
        payment.loanCode.toLowerCase().includes(searchTerm.toLowerCase())
    );

    const totalAmount = filteredPayments.reduce((sum, p) => sum + p.amount, 0);
    const validatedCount = filteredPayments.filter(p => p.qrValidated && p.gpsValidated).length;

    if (loading) {
        return (
            <div className="p-6">
                <div className="flex items-center justify-center h-64">
                    <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-blue-600"></div>
                </div>
            </div>
        );
    }

    return (
        <div className="p-6">
            {/* Header */}
            <div className="mb-6">
                <h1 className="text-3xl font-bold text-gray-900 mb-2">Pagos Registrados</h1>
                <p className="text-gray-600">Administración de pagos con validación QR + GPS</p>
            </div>

            {/* Stats Cards */}
            <div className="grid grid-cols-1 md:grid-cols-4 gap-6 mb-6">
                <div className="bg-white rounded-lg shadow p-6">
                    <div className="flex items-center justify-between">
                        <div>
                            <p className="text-sm text-gray-600 mb-1">Total Pagos</p>
                            <p className="text-2xl font-bold text-gray-900">{filteredPayments.length}</p>
                        </div>
                        <DollarSign className="w-10 h-10 text-blue-500" />
                    </div>
                </div>

                <div className="bg-white rounded-lg shadow p-6">
                    <div className="flex items-center justify-between">
                        <div>
                            <p className="text-sm text-gray-600 mb-1">Monto Total</p>
                            <p className="text-2xl font-bold text-green-600">${totalAmount.toFixed(2)}</p>
                        </div>
                        <DollarSign className="w-10 h-10 text-green-500" />
                    </div>
                </div>

                <div className="bg-white rounded-lg shadow p-6">
                    <div className="flex items-center justify-between">
                        <div>
                            <p className="text-sm text-gray-600 mb-1">Validados</p>
                            <p className="text-2xl font-bold text-blue-600">{validatedCount}</p>
                        </div>
                        <CheckCircle className="w-10 h-10 text-blue-500" />
                    </div>
                </div>

                <div className="bg-white rounded-lg shadow p-6">
                    <div className="flex items-center justify-between">
                        <div>
                            <p className="text-sm text-gray-600 mb-1">% Validación</p>
                            <p className="text-2xl font-bold text-purple-600">
                                {filteredPayments.length > 0 ? ((validatedCount / filteredPayments.length) * 100).toFixed(0) : 0}%
                            </p>
                        </div>
                        <CheckCircle className="w-10 h-10 text-purple-500" />
                    </div>
                </div>
            </div>

            {/* Filters and Search */}
            <div className="bg-white rounded-lg shadow p-4 mb-6">
                <div className="flex flex-col md:flex-row gap-4 items-center justify-between">
                    <div className="flex gap-2">
                        {RANGES.map((r) => (
                            <button
                                key={r.key}
                                type="button"
                                onClick={() => setRange(r.key)}
                                className={`px-4 py-2 rounded-lg font-medium ${
                                    range === r.key ? 'bg-blue-600 text-white' : 'bg-gray-100 text-gray-700 hover:bg-gray-200'
                                }`}
                            >
                                {r.label}
                            </button>
                        ))}
                    </div>

                    <input
                        type="text"
                        placeholder="Buscar por cliente, código de pago o préstamo..."
                        value={searchTerm}
                        onChange={(e) => setSearchTerm(e.target.value)}
                        className="px-4 py-2 border border-gray-300 rounded-lg w-full md:w-96 focus:ring-2 focus:ring-blue-500 focus:border-transparent"
                    />
                </div>
            </div>

            {/* Payments Table */}
            <div className="bg-white rounded-lg shadow overflow-hidden">
                <div className="overflow-x-auto">
                    <table className="w-full">
                        <thead className="bg-gray-50 border-b border-gray-200">
                            <tr>
                                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">
                                    Código
                                </th>
                                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">
                                    Cliente
                                </th>
                                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">
                                    Préstamo
                                </th>
                                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">
                                    Cobrador
                                </th>
                                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">
                                    Monto
                                </th>
                                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">
                                    Validación
                                </th>
                                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">
                                    Fecha
                                </th>
                            </tr>
                        </thead>
                        <tbody className="bg-white divide-y divide-gray-200">
                            {filteredPayments.length === 0 ? (
                                <tr>
                                    <td colSpan={7} className="px-6 py-12 text-center text-gray-500">
                                        No se encontraron pagos
                                    </td>
                                </tr>
                            ) : (
                                filteredPayments.map((payment) => (
                                    <tr key={payment.id} className="hover:bg-gray-50 transition-colors">
                                        <td className="px-6 py-4 whitespace-nowrap">
                                            <div className="flex items-center">
                                                <FileText className="w-4 h-4 text-gray-400 mr-2" />
                                                <span className="text-sm font-mono text-gray-900">{payment.paymentCode}</span>
                                            </div>
                                        </td>
                                        <td className="px-6 py-4 whitespace-nowrap">
                                            <div className="flex items-center">
                                                <User className="w-4 h-4 text-gray-400 mr-2" />
                                                <span className="text-sm text-gray-900">{payment.clientName}</span>
                                            </div>
                                        </td>
                                        <td className="px-6 py-4 whitespace-nowrap">
                                            <span className="text-sm font-mono text-gray-600">{payment.loanCode}</span>
                                        </td>
                                        <td className="px-6 py-4 whitespace-nowrap">
                                            <span className="text-sm text-gray-600">{payment.collectorName}</span>
                                        </td>
                                        <td className="px-6 py-4 whitespace-nowrap">
                                            <span className="text-sm font-bold text-green-600">${payment.amount.toFixed(2)}</span>
                                            <span className="text-xs text-gray-500 block">{payment.paymentMethod}</span>
                                        </td>
                                        <td className="px-6 py-4 whitespace-nowrap">
                                            <div className="flex gap-2">
                                                {payment.qrValidated ? (
                                                    <span className="inline-flex items-center px-2 py-1 rounded-full text-xs font-medium bg-green-100 text-green-800">
                                                        <CheckCircle className="w-3 h-3 mr-1" />
                                                        QR                                                     </span>
                                                ) : (
                                                    <span className="inline-flex items-center px-2 py-1 rounded-full text-xs font-medium bg-red-100 text-red-800">
                                                        QR                                                     </span>
                                                )}
                                                {payment.gpsValidated ? (
                                                    <span className="inline-flex items-center px-2 py-1 rounded-full text-xs font-medium bg-green-100 text-green-800">
                                                        <MapPin className="w-3 h-3 mr-1" />
                                                        GPS                                                     </span>
                                                ) : (
                                                    <span className="inline-flex items-center px-2 py-1 rounded-full text-xs font-medium bg-red-100 text-red-800">
                                                        GPS                                                     </span>
                                                )}
                                            </div>
                                            {payment.gpsValidated && (
                                                <span className="text-xs text-gray-500 block mt-1">
                                                    {payment.distanceMeters.toFixed(0)}m
                                                </span>
                                            )}
                                        </td>
                                        <td className="px-6 py-4 whitespace-nowrap">
                                            <div className="flex items-center">
                                                <Calendar className="w-4 h-4 text-gray-400 mr-2" />
                                                <span className="text-sm text-gray-600">
                                                    {new Date(payment.paymentDate).toLocaleString('es-MX', {
                                                        day: '2-digit',
                                                        month: '2-digit',
                                                        year: 'numeric',
                                                        hour: '2-digit',
                                                        minute: '2-digit'
                                                    })}
                                                </span>
                                            </div>
                                        </td>
                                    </tr>
                                ))
                            )}
                        </tbody>
                    </table>
                </div>
            </div>
        </div>
    );
}
