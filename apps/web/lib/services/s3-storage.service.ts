/**
 * S3 Storage Service - File upload/download using MinIO
 * SRS v2.2: RF-01 (Expediente con fotos S3)
 * Backend: MinIO configured at localhost:9000
 */

import apiService from './api.service';

export interface UploadOptions {
    file: File;
    loanId?: string;
    clientId?: string;
    documentType?: 'ID' | 'PROOF_INCOME' | 'PROOF_ADDRESS' | 'COLLATERAL' | 'OTHER';
    onProgress?: (progress: number) => void;
}

export interface UploadResponse {
    fileId: string;
    fileName: string;
    fileSize: number;
    mimeType: string;
    url: string;
    thumbnailUrl?: string;
    uploadedAt: string;
}

export interface FileMetadata {
    id: string;
    fileName: string;
    fileSize: number;
    mimeType: string;
    url: string;
    thumbnailUrl?: string;
    entityType: 'LOAN' | 'CLIENT' | 'PAYMENT';
    entityId: string;
    documentType?: string;
    uploadedBy: string;
    uploadedAt: string;
}

class S3StorageService {
    private readonly basePath = '/storage';

    /**
     * Upload a file to S3 (MinIO)
     * Supports progress tracking for UX
     */
    async uploadFile(options: UploadOptions): Promise<UploadResponse> {
        const { file, loanId, clientId, documentType, onProgress } = options;

        const formData = new FormData();
        formData.append('file', file);

        if (loanId) formData.append('loanId', loanId);
        if (clientId) formData.append('clientId', clientId);
        if (documentType) formData.append('documentType', documentType);

        // Use XMLHttpRequest for progress tracking
        if (onProgress) {
            return this.uploadWithProgress(formData, onProgress);
        }

        // Standard fetch upload
        return apiService.post<UploadResponse>(`${this.basePath}/upload`, formData, {
            headers: {
                // Let browser set Content-Type with boundary for multipart/form-data
                'Content-Type': undefined as any,
            },
        });
    }

    /**
     * Upload with progress tracking using XMLHttpRequest
     */
    private uploadWithProgress(
        formData: FormData,
        onProgress: (progress: number) => void
    ): Promise<UploadResponse> {
        return new Promise((resolve, reject) => {
            const xhr = new XMLHttpRequest();

            // Progress tracking
            xhr.upload.addEventListener('progress', (event) => {
                if (event.lengthComputable) {
                    const progress = Math.round((event.loaded / event.total) * 100);
                    onProgress(progress);
                }
            });

            // Success handler
            xhr.addEventListener('load', () => {
                if (xhr.status >= 200 && xhr.status < 300) {
                    try {
                        const response = JSON.parse(xhr.responseText);
                        resolve(response);
                    } catch (error) {
                        reject(new Error('Invalid JSON response'));
                    }
                } else {
                    reject(new Error(`Upload failed: ${xhr.statusText}`));
                }
            });

            // Error handler
            xhr.addEventListener('error', () => {
                reject(new Error('Network error during upload'));
            });

            // Get token from API service
            const token = apiService.getToken();
            const baseURL = apiService.getBaseURL();

            xhr.open('POST', `${baseURL}${this.basePath}/upload`);
            if (token) {
                xhr.setRequestHeader('Authorization', `Bearer ${token}`);
            }

            xhr.send(formData);
        });
    }

    /**
     * Upload multiple files
     */
    async uploadMultiple(
        files: File[],
        options: Omit<UploadOptions, 'file'>
    ): Promise<UploadResponse[]> {
        const uploads = files.map((file) =>
            this.uploadFile({ ...options, file })
        );

        return Promise.all(uploads);
    }

    /**
     * Get file metadata by ID
     */
    async getFileMetadata(fileId: string): Promise<FileMetadata> {
        return apiService.get<FileMetadata>(`${this.basePath}/files/${fileId}`);
    }

    /**
     * Get all files for a loan
     */
    async getLoanFiles(loanId: string): Promise<FileMetadata[]> {
        return apiService.get<FileMetadata[]>(`${this.basePath}/loans/${loanId}/files`);
    }

    /**
     * Get all files for a client
     */
    async getClientFiles(clientId: string): Promise<FileMetadata[]> {
        return apiService.get<FileMetadata[]>(`${this.basePath}/clients/${clientId}/files`);
    }

    /**
     * Delete a file
     */
    async deleteFile(fileId: string): Promise<void> {
        return apiService.delete(`${this.basePath}/files/${fileId}`);
    }

    /**
     * Generate presigned URL for direct download
     * Useful for private files
     */
    async getPresignedUrl(fileId: string, expiresIn: number = 3600): Promise<string> {
        const response = await apiService.post<{ url: string }>(
            `${this.basePath}/files/${fileId}/presigned-url`,
            { expiresIn }
        );
        return response.url;
    }

    /**
     * Download file as blob
     */
    async downloadFile(fileId: string): Promise<Blob> {
        const url = await this.getPresignedUrl(fileId);
        const response = await fetch(url);

        if (!response.ok) {
            throw new Error(`Failed to download file: ${response.statusText}`);
        }

        return response.blob();
    }

    /**
     * Helper: Validate file before upload
     */
    validateFile(file: File, maxSizeMB: number = 10): { valid: boolean; error?: string } {
        // Check file size
        const maxSizeBytes = maxSizeMB * 1024 * 1024;
        if (file.size > maxSizeBytes) {
            return {
                valid: false,
                error: `File size exceeds ${maxSizeMB}MB limit`,
            };
        }

        // Check file type (images and PDFs)
        const allowedTypes = [
            'image/jpeg',
            'image/png',
            'image/webp',
            'image/gif',
            'application/pdf',
        ];

        if (!allowedTypes.includes(file.type)) {
            return {
                valid: false,
                error: 'Only images (JPEG, PNG, WebP, GIF) and PDF files are allowed',
            };
        }

        return { valid: true };
    }

    /**
     * Helper: Format file size for display
     */
    formatFileSize(bytes: number): string {
        if (bytes === 0) return '0 Bytes';

        const k = 1024;
        const sizes = ['Bytes', 'KB', 'MB', 'GB'];
        const i = Math.floor(Math.log(bytes) / Math.log(k));

        return Math.round(bytes / Math.pow(k, i) * 100) / 100 + ' ' + sizes[i];
    }
}

export const s3StorageService = new S3StorageService();
export default s3StorageService;
