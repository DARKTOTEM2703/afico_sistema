"use client"

export default function ErrorPage({
    error,
}: {
    error: Error & { digest?: string }
}) {
    return (
        <div className="min-h-screen flex items-center justify-center p-4">
            <div className="text-center max-w-md">
                <h1 className="text-3xl font-bold text-destructive mb-4">Error</h1>
                <p className="text-muted-foreground mb-6">
                    {error.message || 'An unexpected error occurred'}
                </p>
                <a
                    href="/"
                    className="inline-block px-6 py-2 bg-primary text-primary-foreground rounded-lg hover:bg-primary/90"
                >
                    Return Home
                </a>
            </div>
        </div>
    )
}
