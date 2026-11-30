/**
 * File Upload Validators - Zod schemas for S3 file uploads
 * SRS v2.2: RF-01 (Expediente con fotos)
 */

import { z } from 'zod';

// Document types for loan/client files
export const documentTypeSchema = z.enum([
    'ID',
    'PROOF_INCOME',
    'PROOF_ADDRESS',
    'COLLATERAL',
    'CONTRACT',
    'PAYMENT_RECEIPT',
    'OTHER',
]);

// File upload schema
export const fileUploadSchema = z.object({
    file: z
        .instanceof(File)
        .refine((file) => file.size > 0, 'File cannot be empty')
        .refine((file) => file.size <= 10 * 1024 * 1024, 'File size must be less than 10MB')
        .refine(
            (file) => {
                const allowedTypes = [
                    'image/jpeg',
                    'image/png',
                    'image/webp',
                    'image/gif',
                    'application/pdf',
                ];
                return allowedTypes.includes(file.type);
            },
            'File must be an image (JPEG, PNG, WebP, GIF) or PDF'
        ),

    documentType: documentTypeSchema,

    loanId: z.coerce.number().int().positive('Invalid loan ID').optional(),

    clientId: z.coerce.number().int().positive('Invalid client ID').optional(),

    description: z
        .string()
        .max(500, 'Description cannot exceed 500 characters')
        .optional(),
});

// Multiple files upload schema
export const multipleFilesUploadSchema = z.object({
    files: z
        .array(z.instanceof(File))
        .min(1, 'At least one file is required')
        .max(10, 'Maximum 10 files can be uploaded at once')
        .refine(
            (files) => files.every((file) => file.size <= 10 * 1024 * 1024),
            'Each file must be less than 10MB'
        )
        .refine(
            (files) => {
                const allowedTypes = [
                    'image/jpeg',
                    'image/png',
                    'image/webp',
                    'image/gif',
                    'application/pdf',
                ];
                return files.every((file) => allowedTypes.includes(file.type));
            },
            'All files must be images (JPEG, PNG, WebP, GIF) or PDF'
        ),

    documentType: documentTypeSchema,

    entityId: z.coerce.number().int().positive('Invalid entity ID'),

    entityType: z.enum(['LOAN', 'CLIENT', 'PAYMENT']),
});

// File metadata schema
export const fileMetadataSchema = z.object({
    fileId: z.coerce.number().int().positive('Invalid file ID'),

    fileName: z.string().min(1, 'File name is required'),

    fileSize: z.number().positive('File size must be positive'),

    mimeType: z.string().min(1, 'MIME type is required'),

    url: z.string().url('Invalid URL'),

    thumbnailUrl: z.string().url('Invalid URL').optional(),

    documentType: documentTypeSchema,

    entityType: z.enum(['LOAN', 'CLIENT', 'PAYMENT']),

    entityId: z.coerce.number().int().positive('Invalid entity ID'),

    uploadedBy: z.string().uuid('Invalid user ID'),

    uploadedAt: z.string().datetime(),
});

// Export types
export type FileUploadData = z.infer<typeof fileUploadSchema>;
export type MultipleFilesUploadData = z.infer<typeof multipleFilesUploadSchema>;
export type FileMetadata = z.infer<typeof fileMetadataSchema>;
