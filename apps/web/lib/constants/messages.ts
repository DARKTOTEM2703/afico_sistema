/**
 * Error Messages Constants
 * Best Practice: Centralized user-facing messages
 */

export const ERROR_MESSAGES = {
  // Network errors
  NETWORK_ERROR: 'Error de conexión. Verifica tu internet.',
  TIMEOUT_ERROR: 'La solicitud tardó demasiado. Intenta de nuevo.',
  SERVER_ERROR: 'Error del servidor. Intenta más tarde.',

  // Auth errors
  INVALID_CREDENTIALS: 'Credenciales inválidas',
  INVALID_TOKEN: 'Token inválido o expirado',
  SESSION_EXPIRED: 'Tu sesión ha expirado. Inicia sesión nuevamente.',
  UNAUTHORIZED: 'No tienes autorización para esta acción',

  // Validation errors
  REQUIRED_FIELD: 'Este campo es requerido',
  INVALID_EMAIL: 'Correo electrónico inválido',
  INVALID_PHONE: 'Número de teléfono inválido',
  INVALID_AMOUNT: 'Monto inválido',
  INVALID_DATE: 'Fecha inválida',

  // Business logic errors
  INSUFFICIENT_BALANCE: 'Saldo insuficiente',
  LOAN_NOT_FOUND: 'Préstamo no encontrado',
  PAYMENT_ALREADY_PROCESSED: 'Este pago ya fue procesado',
  INVALID_INSTALLMENT: 'Número de cuota inválido',

  // GPS errors
  GPS_NOT_AVAILABLE: 'GPS no disponible en este dispositivo',
  GPS_PERMISSION_DENIED: 'Permiso de ubicación denegado',
  GPS_TIMEOUT: 'No se pudo obtener la ubicación',

  // Offline errors
  OFFLINE_MODE: 'Estás offline. Los cambios se sincronizarán cuando tengas conexión.',
  SYNC_FAILED: 'Error al sincronizar datos',
  SYNC_PARTIAL: 'Algunos datos no pudieron sincronizarse',

  // Generic
  SOMETHING_WRONG: 'Algo salió mal. Intenta de nuevo.',
  TRY_AGAIN_LATER: 'Intenta más tarde',
} as const;

export const SUCCESS_MESSAGES = {
  LOAN_CREATED: 'Préstamo creado exitosamente',
  PAYMENT_PROCESSED: 'Pago registrado exitosamente',
  PAYMENT_SYNCED: 'Pagos sincronizados correctamente',
  MAGIC_LINK_SENT: 'Link mágico enviado a tu correo',
  LOGIN_SUCCESS: 'Sesión iniciada correctamente',
  LOGOUT_SUCCESS: 'Sesión cerrada',
  PROFILE_UPDATED: 'Perfil actualizado',
  DATA_SAVED: 'Datos guardados correctamente',
} as const;

export const INFO_MESSAGES = {
  LOADING: 'Cargando...',
  SAVING: 'Guardando...',
  SYNCING: 'Sincronizando...',
  PROCESSING: 'Procesando...',
  NO_DATA: 'No hay datos disponibles',
  NO_RESULTS: 'No se encontraron resultados',
  EMPTY_LIST: 'La lista está vacía',
} as const;
