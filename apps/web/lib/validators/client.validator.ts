/**
 * Client Validators - Zod schemas for client management
 * SRS v2.2: KYC validation requirements
 */

import { z } from 'zod';

// Document types
export const documentTypeSchema = z.enum([
    'DNI',
    'PASSPORT',
    'DRIVER_LICENSE',
    'OTHER',
]);

// Client creation schema
export const createClientSchema = z.object({
    // Personal Information
    firstName: z
        .string()
        .min(2, 'First name must be at least 2 characters')
        .max(50, 'First name cannot exceed 50 characters')
        .regex(/^[a-zA-ZáéíóúÁÉÍÓÚñÑ\s]+$/, 'First name can only contain letters and spaces'),

    lastName: z
        .string()
        .min(2, 'Last name must be at least 2 characters')
        .max(50, 'Last name cannot exceed 50 characters')
        .regex(/^[a-zA-ZáéíóúÁÉÍÓÚñÑ\s]+$/, 'Last name can only contain letters and spaces'),

    // Contact Information
    email: z
        .string()
        .email('Invalid email address')
        .max(100, 'Email cannot exceed 100 characters')
        .optional()
        .or(z.literal('')),

    phone: z
        .string()
        .regex(/^[\d\s\-\+\(\)]{10,20}$/, 'Invalid phone number format')
        .min(10, 'Phone must be at least 10 digits'),

    alternatePhone: z
        .string()
        .regex(/^[\d\s\-\+\(\)]{10,20}$/, 'Invalid phone number format')
        .optional()
        .or(z.literal('')),

    // Document Information
    documentType: documentTypeSchema,

    documentNumber: z
        .string()
        .min(6, 'Document number must be at least 6 characters')
        .max(20, 'Document number cannot exceed 20 characters')
        .regex(/^[A-Z0-9\-]+$/, 'Document number can only contain uppercase letters, numbers, and hyphens'),

    // Address
    address: z
        .string()
        .min(10, 'Address must be at least 10 characters')
        .max(200, 'Address cannot exceed 200 characters'),

    city: z
        .string()
        .min(2, 'City name must be at least 2 characters')
        .max(50, 'City name cannot exceed 50 characters'),

    state: z
        .string()
        .min(2, 'State name must be at least 2 characters')
        .max(50, 'State name cannot exceed 50 characters'),

    zipCode: z
        .string()
        .regex(/^\d{4,10}$/, 'ZIP code must be 4-10 digits')
        .optional()
        .or(z.literal('')),

    // GPS Coordinates
    gpsLatitude: z
        .number()
        .min(-90, 'Latitude must be between -90 and 90')
        .max(90, 'Latitude must be between -90 and 90')
        .optional(),

    gpsLongitude: z
        .number()
        .min(-180, 'Longitude must be between -180 and 180')
        .max(180, 'Longitude must be between -180 and 180')
        .optional(),

    // Financial Information
    monthlyIncome: z
        .number()
        .positive('Monthly income must be positive')
        .optional(),

    employmentStatus: z
        .enum(['EMPLOYED', 'SELF_EMPLOYED', 'UNEMPLOYED', 'RETIRED'])
        .optional(),

    // References
    references: z
        .array(
            z.object({
                name: z.string().min(2, 'Reference name required'),
                phone: z.string().regex(/^[\d\s\-\+\(\)]{10,20}$/, 'Invalid phone'),
                relationship: z.string().min(2, 'Relationship required'),
            })
        )
        .max(3, 'Maximum 3 references')
        .optional(),
});

// Client update schema (all fields optional)
export const updateClientSchema = createClientSchema.partial();

// Client search/filter schema
export const clientFiltersSchema = z.object({
    search: z.string().optional(),
    documentType: documentTypeSchema.optional(),
    city: z.string().optional(),
    state: z.string().optional(),
    minIncome: z.number().positive().optional(),
    maxIncome: z.number().positive().optional(),
    employmentStatus: z.enum(['EMPLOYED', 'SELF_EMPLOYED', 'UNEMPLOYED', 'RETIRED']).optional(),
});

// KYC validation schema
export const kycValidationSchema = z.object({
    clientId: z.coerce.number().int().positive('Invalid client ID'),

    documentVerified: z.boolean(),

    addressVerified: z.boolean(),

    incomeVerified: z.boolean(),

    referencesVerified: z.boolean(),

    creditCheckPassed: z.boolean(),

    notes: z.string().max(1000, 'Notes cannot exceed 1000 characters').optional(),

    verifiedBy: z.string().uuid('Invalid verifier ID'),

    verificationDate: z.string().datetime(),
});

// Export types
export type CreateClientFormData = z.infer<typeof createClientSchema>;
export type UpdateClientFormData = z.infer<typeof updateClientSchema>;
export type ClientFiltersData = z.infer<typeof clientFiltersSchema>;
export type KYCValidationData = z.infer<typeof kycValidationSchema>;
