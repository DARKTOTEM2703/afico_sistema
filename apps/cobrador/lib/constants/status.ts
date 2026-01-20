/**
 * Status Color Constants
 * SRS v2.2: RN-02 (Traffic Light System)
 */

export const STATUS_COLORS = {
  PAID: {
    color: 'GREEN',
    emoji: '🟢',
    label: 'Pagado',
    className: 'bg-green-100 text-green-800 border-green-200',
  },
  OVERDUE: {
    color: 'RED',
    emoji: '🔴',
    label: 'Mora',
    className: 'bg-red-100 text-red-800 border-red-200',
  },
  CURRENT: {
    color: 'BLUE',
    emoji: '🔵',
    label: 'Día Actual',
    className: 'bg-blue-100 text-blue-800 border-blue-200',
  },
  PARTIAL: {
    color: 'YELLOW',
    emoji: '🟡',
    label: 'Pago Parcial',
    className: 'bg-yellow-100 text-yellow-800 border-yellow-200',
  },
  PENDING: {
    color: 'WHITE',
    emoji: '⚪',
    label: 'Pendiente',
    className: 'bg-gray-50 text-gray-600 border-gray-200',
  },
  HOLIDAY: {
    color: 'STRIKETHROUGH',
    emoji: '❌',
    label: 'Inhábil',
    className: 'bg-gray-100 text-gray-400 line-through border-gray-200',
  },
} as const;

export const LOAN_STATUS = {
  PENDING: {
    label: 'Pendiente',
    color: 'yellow',
    icon: 'clock',
  },
  ACTIVE: {
    label: 'Activo',
    color: 'blue',
    icon: 'play',
  },
  PAID: {
    label: 'Pagado',
    color: 'green',
    icon: 'check',
  },
  OVERDUE: {
    label: 'Vencido',
    color: 'red',
    icon: 'alert',
  },
  REFINANCED: {
    label: 'Refinanciado',
    color: 'purple',
    icon: 'refresh',
  },
} as const;

export const PAYMENT_METHODS = {
  CASH: {
    label: 'Efectivo',
    icon: 'cash',
    requiresGPS: true,
  },
  BANK_TRANSFER: {
    label: 'Transferencia Bancaria',
    icon: 'bank',
    requiresGPS: false,
  },
  MERCADO_PAGO: {
    label: 'Mercado Pago',
    icon: 'mercado-pago',
    requiresGPS: false,
  },
  STRIPE: {
    label: 'Tarjeta (Stripe)',
    icon: 'credit-card',
    requiresGPS: false,
  },
  OXXO: {
    label: 'OXXO',
    icon: 'store',
    requiresGPS: false,
  },
} as const;

export const LOAN_FREQUENCIES = {
  DAILY: {
    label: 'Diario',
    description: 'Lunes a Sábado (domingos excluidos)',
    icon: 'calendar-day',
  },
  WEEKLY: {
    label: 'Semanal',
    description: 'Una vez por semana',
    icon: 'calendar-week',
  },
} as const;
