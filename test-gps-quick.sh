#!/bin/bash

# Script rápido para probar el sistema de GPS sin necesidad de dispositivo real
# Uso: bash test-gps-quick.sh

echo "🧪 Test Rápido - Sistema de Rastreo GPS"
echo "======================================"
echo ""

# Paso 1: Crear datos de prueba
echo "1️⃣ Creando datos de prueba en el backend..."
curl -s http://localhost:3000/api/test-location | jq .

echo ""
echo "✅ Datos de prueba creados"
echo ""

# Paso 2: Verificar que se guardaron
echo "2️⃣ Verificando ubicaciones guardadas..."
curl -s http://localhost:3000/api/collectors/location | jq .

echo ""
echo "======================================"
echo ""
echo "📱 Ahora abre en tu navegador:"
echo ""
echo "   🟢 Admin (Ver rastreo en vivo):"
echo "   → http://localhost:3001/app/collectors-tracking"
echo ""
echo "   📊 Deberías ver:"
echo "   • Mapa con 3 marcadores en CDMX"
echo "   • Uno verde 🟢 (activo)"
echo "   • Uno amarillo 🟡 (inactivo)"
echo "   • Uno rojo 🔴 (offline)"
echo ""
echo "======================================"
