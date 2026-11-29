import { z } from 'zod'

export const AUTH_MESSAGES = {
  emailRequired: 'Informe seu e-mail',
  emailInvalid: 'Informe um e-mail válido',
  passwordRequired: 'Informe sua senha',
} as const

/** E-mail: obrigatório, espaços externos removidos e formato válido. */
export const emailSchema = z
  .string()
  .trim()
  .min(1, { error: AUTH_MESSAGES.emailRequired })
  .pipe(z.email({ error: AUTH_MESSAGES.emailInvalid }))

/**
 * Senha de login: apenas obrigatória. Não impõe regras de criação, não é aparada nem alterada,
 * e seu valor nunca é registrado ou persistido.
 */
export const passwordSchema = z.string().min(1, { error: AUTH_MESSAGES.passwordRequired })

export const loginSchema = z.object({
  email: emailSchema,
  password: passwordSchema,
})

export const forgotPasswordSchema = z.object({
  email: emailSchema,
})

export type LoginValues = z.input<typeof loginSchema>
export type ForgotPasswordValues = z.input<typeof forgotPasswordSchema>
