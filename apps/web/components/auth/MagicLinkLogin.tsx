/**
 * Magic Link Login Component
 * SRS v2.2: RF-07 (Passwordless authentication)
 * UX: Simple email input, OTP code sent to email
 */

'use client';

import { useState } from 'react';
import { useAuth } from '@/lib/hooks/useAuth';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Loader2, Mail, CheckCircle2 } from 'lucide-react';

type UserType = 'CLIENT' | 'COLLECTOR' | 'ADMIN';

export function MagicLinkLogin() {
    const { sendMagicLink, state } = useAuth();
    const [email, setEmail] = useState('');
    const [userType, setUserType] = useState<UserType>('CLIENT');
    const [isSubmitting, setIsSubmitting] = useState(false);
    const [linkSent, setLinkSent] = useState(false);

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setIsSubmitting(true);
        setLinkSent(false);

        try {
            await sendMagicLink(email, userType);
            setLinkSent(true);
        } catch (error) {
            // Error handled by context
            console.error('Failed to send magic link:', error);
        } finally {
            setIsSubmitting(false);
        }
    };

    if (linkSent) {
        return (
            <Card className="w-full max-w-md mx-auto">
                <CardHeader className="text-center">
                    <div className="flex justify-center mb-4">
                        <CheckCircle2 className="h-16 w-16 text-green-500" />
                    </div>
                    <CardTitle>Revisa tu correo</CardTitle>
                    <CardDescription>
                        Te hemos enviado un enlace mágico a <strong>{email}</strong>
                    </CardDescription>
                </CardHeader>
                <CardContent className="space-y-4">
                    <Alert>
                        <Mail className="h-4 w-4" />
                        <AlertDescription>
                            Haz clic en el enlace del correo para iniciar sesión. El enlace expira en 15 minutos.
                        </AlertDescription>
                    </Alert>

                    <Button
                        variant="outline"
                        className="w-full"
                        onClick={() => {
                            setLinkSent(false);
                            setEmail('');
                        }}
                    >
                        Usar otro correo
                    </Button>
                </CardContent>
            </Card>
        );
    }

    return (
        <Card className="w-full max-w-md mx-auto">
            <CardHeader className="text-center">
                <CardTitle>Iniciar Sesión</CardTitle>
                <CardDescription>
                    Ingresa tu correo y te enviaremos un enlace para acceder
                </CardDescription>
            </CardHeader>
            <CardContent>
                <form onSubmit={handleSubmit} className="space-y-4">
                    {state.error && (
                        <Alert variant="destructive">
                            <AlertDescription>{state.error}</AlertDescription>
                        </Alert>
                    )}

                    <div className="space-y-2">
                        <Label htmlFor="email">Correo electrónico</Label>
                        <Input
                            id="email"
                            type="email"
                            placeholder="tu@correo.com"
                            value={email}
                            onChange={(e) => setEmail(e.target.value)}
                            required
                            disabled={isSubmitting}
                            autoFocus
                        />
                    </div>

                    <div className="space-y-2">
                        <Label htmlFor="userType">Tipo de usuario</Label>
                        <select
                            id="userType"
                            value={userType}
                            onChange={(e) => setUserType(e.target.value as UserType)}
                            disabled={isSubmitting}
                            className="w-full h-10 px-3 rounded-md border border-input bg-background"
                        >
                            <option value="CLIENT">Cliente</option>
                            <option value="COLLECTOR">Cobrador</option>
                            <option value="ADMIN">Administrador</option>
                        </select>
                    </div>

                    <Button
                        type="submit"
                        className="w-full"
                        disabled={isSubmitting || !email}
                    >
                        {isSubmitting ? (
                            <>
                                <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                                Enviando...
                            </>
                        ) : (
                            <>
                                <Mail className="mr-2 h-4 w-4" />
                                Enviar enlace mágico
                            </>
                        )}
                    </Button>

                    <p className="text-xs text-center text-muted-foreground">
                        No usamos contraseñas. Te enviaremos un enlace seguro para iniciar sesión.
                    </p>
                </form>
            </CardContent>
        </Card>
    );
}

export default MagicLinkLogin;
