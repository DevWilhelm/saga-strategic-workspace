import { z } from 'zod';

export const businessLineSchema = z.object({
  name: z
    .string()
    .min(1, 'Business line name is required')
    .max(100, 'Business line name must not exceed 100 characters'),
  description: z
    .string()
    .max(500, 'Description must not exceed 500 characters')
    .optional()
    .nullable(),
  status: z.enum(['ACTIVE', 'INACTIVE']),
  hasDealSide: z.boolean(),
});

export type BusinessLineFormValues = z.infer<typeof businessLineSchema>;
