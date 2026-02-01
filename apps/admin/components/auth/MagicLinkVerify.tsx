/**
 * Magic Link Verify Component
 * SRS v2.2: RF-07 (Verify magic link token from email)
 * UX: Auto-verify token from URL, redirect on success
 */

'use client';

import { useEffect, useState } from 'react';
import { useRouter, useSearchParams } from 'next/navigation';
import { useAuth } from '@/lib/hooks/useAuth';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Loader2, CheckCircle2, XCircle } from 'lucide-react';
import { Button } from '@/components/ui/button';

type VerifyStatus = 'verifying' | 'success' | 'error';

export function MagicLinkVerify() {
    const { verifyMagicLink, state } = useAuth();
    const router = useRouter();
    const searchParams = useSearchParams();
    const [status, setStatus] = useState<VerifyStatus>('verifying');
    const [errorMessage, setErrorMessage] = useState('');

    useEffect(() => {
        const token = searchParams.get('token');

        if (!token) {
            setStatus('error');
            setErrorMessage('Token no encontrado en la URL');
            return;
        }

        const verify = async () => {
            try {
                await verifyMagicLink(token);
                setStatus('success');

                // Redirect based on user role
                setTimeout(() => {
                    if (state.user?.role === 'ADMIN') {
                        router.push('/');
                    } else if (state.user?.role === 'COLLECTOR') {
                        router.push('/cobros');
                    } else {
                        router.push('/portal');
                    }
                }, 2000);
            } catch (error) {
                setStatus('error');
                setErrorMessage(
                    error instanceof Error ? error.message : 'Token inválido o expirado'
                );
            }
        };

        verify();
    }, [searchParams, verifyMagicLink, router, state.user]);

    return (
        <div className="min-h-screen flex items-center justify-center p-4">
            <Card className="w-full max-w-md">
                <CardHeader className="text-center">
                    <div className="flex justify-center mb-4">
                        {status === 'verifying' && (
                            <Loader2 className="h-16 w-16 animate-spin text-primary" />
                        )}
                        {status === 'success' && (
                            <CheckCircle2 className="h-16 w-16 text-green-500" />
                        )}
                        {status === 'error' && (
                            <XCircle className="h-16 w-16 text-destructive" />
                        )}
                    </div>

                    <CardTitle>
                        {status === 'verifying' && 'Verificando...'}
                        {status === 'success' && '¡Autenticación exitosa!'}
                        {status === 'error' && 'Error de verificación'}
                    </CardTitle>

                    <CardDescription>
                        {status === 'verifying' && 'Estamos verificando tu enlace mágico'}
                        {status === 'success' && 'Redirigiendo a tu panel...'}
                        {status === 'error' && 'No pudimos verificar tu enlace'}
                    </CardDescription>
                </CardHeader>

                <CardContent>
                    {status === 'error' && (
                        <div className="space-y-4">
                            <Alert variant="destructive">
                                <AlertDescription>
                                    {errorMessage || state.error || 'Error desconocido'}
                                </AlertDescription>
                            </Alert>

                            <Button
                                onClick={() => router.push('/login')}
                                className="w-full"
                                variant="outline"
                            >
                                Volver a intentar
                            </Button>
                        </div>
                    )}

                    {status === 'success' && state.user && (
                        <Alert>
                            <CheckCircle2 className="h-4 w-4" />
                            <AlertDescription>
                                Bienvenido, <strong>{state.user.name}</strong>
                            </AlertDescription>
                        </Alert>
                    )}
                </CardContent>
            </Card>
        </div>
    );
}

export default MagicLinkVerify;
