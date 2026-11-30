/**
 * Auth Validators - Zod schemas for authentication forms
 * SRS v2.2: RF-07 (Magic Link)
 */

import { z } from 'zod';

export const magicLinkSchema = z.object({
  email: z.string().email('Invalid email address'),
  
  userType: z.enum(['CLIENT', 'COLLECTOR', 'ADMIN'], {
    errorMap: () => ({ message: 'Invalid user type' }),
  }),
});

export const magicLinkTokenSchema = z.object({
  token: z.string().uuid('Invalid token format'),
});

export type MagicLinkFormData = z.infer<typeof magicLinkSchema>;
export type MagicLinkTokenData = z.infer<typeof magicLinkTokenSchema>;
