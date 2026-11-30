import { useState } from "react"
import { Bell, X, AlertCircle, CheckCircle, Info } from "lucide-react"

interface Notification {
    id: string
    type: "alert" | "success" | "info"
    title: string
    message: string
    time: string
    read: boolean
}

interface NotificationsPanelProps {
    isOpen: boolean
    onClose: () => void
}

export function NotificationsPanel({ isOpen, onClose }: NotificationsPanelProps) {
    const [notifications, setNotifications] = useState<Notification[]>([
        {
            id: "1",
            type: "alert",
            title: "Cliente Atrasado",
            message: "Juan García López tiene 3 días de atraso",
            time: "Hace 1 hora",
            read: false,
        },
        {
            id: "2",
            type: "success",
            title: "Pago Registrado",
            message: "María Rodríguez completó su pago",
            time: "Hace 2 horas",
            read: false,
        },
        {
            id: "3",
            type: "info",
            title: "Nueva Ruta",
            message: "Se agregó 1 cliente a tu ruta",
            time: "Hace 3 horas",
            read: true,
        },
    ])

    const unreadCount = notifications.filter((n) => !n.read).length

    const handleMarkAsRead = (id: string) => {
        setNotifications((prev) =>
            prev.map((n) => (n.id === id ? { ...n, read: true } : n))
        )
    }

    const getIcon = (type: Notification["type"]) => {
        switch (type) {
            case "alert":
                return <AlertCircle className="w-5 h-5 text-red-500" />
            case "success":
                return <CheckCircle className="w-5 h-5 text-green-500" />
            default:
                return <Info className="w-5 h-5 text-blue-500" />
        }
    }

    if (!isOpen) return null

    return (
        <>
            {/* Overlay */}
            <div
                className="fixed inset-0 bg-black/50 z-40"
                onClick={onClose}
            />

            {/* Panel */}
            <div className="fixed right-0 top-0 w-full max-w-[430px] h-full bg-white z-50 flex flex-col shadow-2xl">
                {/* Header */}
                <div className="flex items-center justify-between p-4 border-b border-gray-200">
                    <div className="flex items-center gap-3">
                        <Bell className="w-6 h-6 text-[var(--color-afico-navy)]" />
                        <h2 className="text-xl font-bold text-[var(--color-afico-navy)]">Notificaciones</h2>
                        {unreadCount > 0 && (
                            <span className="bg-red-600 text-white text-xs font-bold px-2 py-1 rounded-full">
                                {unreadCount}
                            </span>
                        )}
                    </div>
                    <button
                        onClick={onClose}
                        className="text-gray-500 hover:text-gray-700 p-1"
                    >
                        <X className="w-6 h-6" />
                    </button>
                </div>

                {/* Notifications List */}
                <div className="flex-1 overflow-y-auto">
                    {notifications.length === 0 ? (
                        <div className="text-center py-12 px-4">
                            <Bell className="w-16 h-16 text-gray-300 mx-auto mb-4" />
                            <p className="text-gray-500">No hay notificaciones</p>
                        </div>
                    ) : (
                        <div className="divide-y divide-gray-200">
                            {notifications.map((notification) => (
                                <div
                                    key={notification.id}
                                    className={`p-4 ${!notification.read ? "bg-blue-50" : "bg-white"
                                        } hover:bg-gray-50 transition-colors`}
                                >
                                    <div className="flex gap-3">
                                        <div className="flex-shrink-0 mt-1">{getIcon(notification.type)}</div>
                                        <div className="flex-1 min-w-0">
                                            <div className="flex items-start justify-between gap-2 mb-1">
                                                <h3
                                                    className={`text-sm font-bold ${!notification.read ? "text-[var(--color-afico-navy)]" : "text-gray-700"
                                                        }`}
                                                >
                                                    {notification.title}
                                                </h3>
                                                <button
                                                    onClick={() => handleMarkAsRead(notification.id)}
                                                    className="text-gray-400 hover:text-gray-600"
                                                >
                                                    <X className="w-4 h-4" />
                                                </button>
                                            </div>
                                            <p className="text-sm text-gray-600 mb-2">{notification.message}</p>
                                            <div className="flex items-center justify-between">
                                                <span className="text-xs text-gray-500">{notification.time}</span>
                                                {!notification.read && (
                                                    <button
                                                        onClick={() => handleMarkAsRead(notification.id)}
                                                        className="text-xs text-blue-600 font-semibold"
                                                    >
                                                        Marcar como leído
                                                    </button>
                                                )}
                                            </div>
                                        </div>
                                    </div>
                                </div>
                            ))}
                        </div>
                    )}
                </div>
            </div>
        </>
    )
}
