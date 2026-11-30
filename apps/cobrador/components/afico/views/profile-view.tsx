import { useState } from "react"
import { User, Phone, Mail, MapPin, Edit3, Save, X, LogOut } from "lucide-react"

interface ProfileViewProps {
    onLogout?: () => void
}

export function ProfileView({ onLogout }: ProfileViewProps) {
    const [isEditing, setIsEditing] = useState(false)
    const [formData, setFormData] = useState({
        name: "Juan Carlos Pérez",
        email: "juan.perez@example.com",
        phone: "+52 999 000 0000",
        zone: "Zona Centro",
    })
    const [tempData, setTempData] = useState(formData)

    const handleSave = () => {
        setFormData(tempData)
        setIsEditing(false)
    }

    const handleCancel = () => {
        setTempData(formData)
        setIsEditing(false)
    }

    return (
        <div className="pb-24 px-4 pt-4">
            {/* Header */}
            <div className="mb-6">
                <div className="flex items-center justify-between mb-4">
                    <h1 className="text-2xl font-bold text-[var(--color-afico-navy)]">Mi Perfil</h1>
                    {!isEditing && (
                        <button
                            onClick={() => setIsEditing(true)}
                            className="flex items-center gap-2 text-[var(--color-afico-navy)] font-semibold text-sm"
                        >
                            <Edit3 className="w-4 h-4" />
                            Editar
                        </button>
                    )}
                </div>

                {/* Avatar */}
                <div className="flex justify-center mb-6">
                    <div className="w-24 h-24 bg-[var(--color-afico-navy)] rounded-full flex items-center justify-center">
                        <User className="w-12 h-12 text-white" />
                    </div>
                </div>
            </div>

            {/* Profile Info */}
            <div className="space-y-3 mb-6">
                {isEditing ? (
                    <>
                        {/* Edit Mode */}
                        <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
                            <label className="block text-xs text-gray-500 uppercase tracking-wide mb-2">
                                Nombre
                            </label>
                            <input
                                type="text"
                                value={tempData.name}
                                onChange={(e) => setTempData({ ...tempData, name: e.target.value })}
                                className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-[var(--color-afico-navy)] focus:border-transparent"
                            />
                        </div>
                        <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
                            <label className="block text-xs text-gray-500 uppercase tracking-wide mb-2">
                                Email
                            </label>
                            <input
                                type="email"
                                value={tempData.email}
                                onChange={(e) => setTempData({ ...tempData, email: e.target.value })}
                                className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-[var(--color-afico-navy)] focus:border-transparent"
                            />
                        </div>
                        <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
                            <label className="block text-xs text-gray-500 uppercase tracking-wide mb-2">
                                Teléfono
                            </label>
                            <input
                                type="tel"
                                value={tempData.phone}
                                onChange={(e) => setTempData({ ...tempData, phone: e.target.value })}
                                className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-[var(--color-afico-navy)] focus:border-transparent"
                            />
                        </div>
                        <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
                            <label className="block text-xs text-gray-500 uppercase tracking-wide mb-2">
                                Zona
                            </label>
                            <input
                                type="text"
                                value={tempData.zone}
                                onChange={(e) => setTempData({ ...tempData, zone: e.target.value })}
                                className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-[var(--color-afico-navy)] focus:border-transparent"
                            />
                        </div>
                        {/* Action Buttons */}
                        <div className="flex gap-3 pt-2">
                            <button
                                onClick={handleSave}
                                className="flex-1 flex items-center justify-center gap-2 bg-green-600 text-white font-semibold py-3 px-4 rounded-xl shadow-sm"
                            >
                                <Save className="w-4 h-4" />
                                Guardar
                            </button>
                            <button
                                onClick={handleCancel}
                                className="flex-1 flex items-center justify-center gap-2 bg-gray-400 text-white font-semibold py-3 px-4 rounded-xl shadow-sm"
                            >
                                <X className="w-4 h-4" />
                                Cancelar
                            </button>
                        </div>
                    </>
                ) : (
                    <>
                        {/* View Mode */}
                        <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
                            <div className="flex items-center gap-3">
                                <User className="w-5 h-5 text-gray-400" />
                                <div>
                                    <p className="text-xs text-gray-500 uppercase tracking-wide">Nombre</p>
                                    <p className="font-semibold text-[var(--color-afico-navy)]">{formData.name}</p>
                                </div>
                            </div>
                        </div>
                        <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
                            <div className="flex items-center gap-3">
                                <Mail className="w-5 h-5 text-gray-400" />
                                <div>
                                    <p className="text-xs text-gray-500 uppercase tracking-wide">Email</p>
                                    <p className="font-semibold text-[var(--color-afico-navy)]">{formData.email}</p>
                                </div>
                            </div>
                        </div>
                        <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
                            <div className="flex items-center gap-3">
                                <Phone className="w-5 h-5 text-gray-400" />
                                <div>
                                    <p className="text-xs text-gray-500 uppercase tracking-wide">Teléfono</p>
                                    <p className="font-semibold text-[var(--color-afico-navy)]">{formData.phone}</p>
                                </div>
                            </div>
                        </div>
                        <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
                            <div className="flex items-center gap-3">
                                <MapPin className="w-5 h-5 text-gray-400" />
                                <div>
                                    <p className="text-xs text-gray-500 uppercase tracking-wide">Zona</p>
                                    <p className="font-semibold text-[var(--color-afico-navy)]">{formData.zone}</p>
                                </div>
                            </div>
                        </div>
                    </>
                )}
            </div>

            {/* Stats */}
            <div className="grid grid-cols-2 gap-3 mb-6">
                <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
                    <p className="text-xs text-gray-500 uppercase tracking-wide mb-1">Clientes</p>
                    <p className="text-2xl font-bold text-[var(--color-afico-navy)]">24</p>
                </div>
                <div className="bg-white rounded-xl p-4 shadow-sm border border-gray-100">
                    <p className="text-xs text-gray-500 uppercase tracking-wide mb-1">Recuperación</p>
                    <p className="text-2xl font-bold text-green-600">94%</p>
                </div>
            </div>

            {/* Options */}
            <div className="space-y-3">
                <button className="w-full bg-white rounded-xl p-4 shadow-sm border border-gray-100 flex items-center justify-between hover:bg-gray-50 transition-colors">
                    <span className="font-semibold text-[var(--color-afico-navy)]">
                        Cambiar Contraseña
                    </span>
                    <span className="text-gray-400">›</span>
                </button>
                <button className="w-full bg-white rounded-xl p-4 shadow-sm border border-gray-100 flex items-center justify-between hover:bg-gray-50 transition-colors">
                    <span className="font-semibold text-[var(--color-afico-navy)]">Notificaciones</span>
                    <span className="text-gray-400">›</span>
                </button>
                <button
                    onClick={onLogout}
                    className="w-full bg-red-50 rounded-xl p-4 shadow-sm border border-red-200 flex items-center justify-center gap-2 hover:bg-red-100 transition-colors"
                >
                    <LogOut className="w-5 h-5 text-red-600" />
                    <span className="font-semibold text-red-600">Cerrar Sesión</span>
                </button>
            </div>
        </div>
    )
}
