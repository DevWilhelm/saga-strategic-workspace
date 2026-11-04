import { z } from 'zod';

export const createAccountSchema = (hasDealSideMap?: Record<string, boolean>) =>
  z
    .object({
      name: z
        .string()
        .min(1, 'Account name is required')
        .max(200, 'Account name must not exceed 200 characters'),
      stage: z.enum(['PRELIMINARY', 'INTERVIEWED']).optional(),
      businessLineId: z.string().min(1, 'Please select a business line'),
      categoryId: z.string().min(1, 'Category is required'),
      subCategoryId: z.string().optional().nullable(),
      serviceId: z.string().min(1, 'Service is required'),
      tier: z.enum(['TIER_1', 'TIER_2', 'TIER_3'], {
        message: 'Please select a tier',
      }),
      ownerId: z.string().min(1, 'Account owner is required'),
      status: z.enum(['ACTIVE', 'INACTIVE']),
      dealSide: z.enum(['BUY_SIDE', 'SELL_SIDE']).optional().nullable(),
      country: z.string().optional().nullable(),
      websiteUrl: z
        .string()
        .optional()
        .nullable()
        .refine(
          (val) => {
            if (!val || val.trim() === '') return true;
            try {
              const parsed = new URL(val);
              return parsed.protocol === 'http:' || parsed.protocol === 'https:';
            } catch {
              return false;
            }
          },
          { message: 'Must be a valid HTTP or HTTPS URL (e.g. https://example.com)' }
        ),
      sourceRef: z.string().optional().nullable(),
      note: z
        .string()
        .max(2000, 'Note must not exceed 2000 characters')
        .optional()
        .nullable(),
    })
    .superRefine((data, ctx) => {
      if (hasDealSideMap && data.businessLineId) {
        const lineHasDealSide = Boolean(hasDealSideMap[data.businessLineId]);
        if (lineHasDealSide && !data.dealSide) {
          ctx.addIssue({
            code: z.ZodIssueCode.custom,
            message: 'Please select a deal orientation (Buy-side or Sell-side)',
            path: ['dealSide'],
          });
        } else if (!lineHasDealSide && data.dealSide) {
          ctx.addIssue({
            code: z.ZodIssueCode.custom,
            message: 'Deal side is not used for this business line',
            path: ['dealSide'],
          });
        }
      }
    });

export const accountSchema = createAccountSchema();

export type AccountFormValues = z.infer<ReturnType<typeof createAccountSchema>>;
