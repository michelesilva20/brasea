import { AUTH_MESSAGES, forgotPasswordSchema, loginSchema } from './auth.ts'

const messages = (result: { success: boolean; error?: { issues: { message: string }[] } }) =>
  result.error?.issues.map((issue) => issue.message) ?? []

describe('loginSchema', () => {
  it('aceita e-mail válido e senha preenchida', () => {
    expect(loginSchema.safeParse({ email: 'chef@restaurante.com.br', password: 'x' }).success).toBe(
      true,
    )
  })

  it('exige e-mail', () => {
    const result = loginSchema.safeParse({ email: '', password: 'x' })
    expect(messages(result)).toContain(AUTH_MESSAGES.emailRequired)
  })

  it('trata e-mail só com espaços como vazio', () => {
    const result = loginSchema.safeParse({ email: '   ', password: 'x' })
    expect(messages(result)).toContain(AUTH_MESSAGES.emailRequired)
  })

  it.each(['semarroba', 'a@', '@b.com', 'a b@c.com'])('rejeita e-mail inválido "%s"', (email) => {
    const result = loginSchema.safeParse({ email, password: 'x' })
    expect(messages(result)).toContain(AUTH_MESSAGES.emailInvalid)
  })

  it('remove espaços externos do e-mail', () => {
    const result = loginSchema.safeParse({ email: '  a@b.com  ', password: 'x' })
    expect(result.success && result.data.email).toBe('a@b.com')
  })

  it('exige senha', () => {
    const result = loginSchema.safeParse({ email: 'a@b.com', password: '' })
    expect(messages(result)).toEqual([AUTH_MESSAGES.passwordRequired])
  })

  it('não altera nem apara a senha e não impõe regras de criação', () => {
    const result = loginSchema.safeParse({ email: 'a@b.com', password: ' 1 ' })
    expect(result.success && result.data.password).toBe(' 1 ')
  })

  it('usa as mensagens oficiais da missão', () => {
    expect(AUTH_MESSAGES).toEqual({
      emailRequired: 'Informe seu e-mail',
      emailInvalid: 'Informe um e-mail válido',
      passwordRequired: 'Informe sua senha',
    })
  })
})

describe('forgotPasswordSchema', () => {
  it('valida apenas o e-mail', () => {
    expect(forgotPasswordSchema.safeParse({ email: 'a@b.com' }).success).toBe(true)
    expect(messages(forgotPasswordSchema.safeParse({ email: '' }))).toContain(
      AUTH_MESSAGES.emailRequired,
    )
    expect(messages(forgotPasswordSchema.safeParse({ email: 'x' }))).toContain(
      AUTH_MESSAGES.emailInvalid,
    )
  })
})
