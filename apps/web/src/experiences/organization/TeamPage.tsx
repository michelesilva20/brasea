import { useEffect, useState } from 'react'
import {
  Badge,
  Button,
  ConfirmDialog,
  Heading,
  Input,
  Modal,
  PageContainer,
  Text,
} from '@brasea/ui'
import { useBusiness } from './BusinessProvider.tsx'
import { listMembers, updateMember, type BusinessRole, type MemberAccess } from './business.ts'

const ROLES: Array<[Exclude<BusinessRole, 'OWNER'>, string, string]> = [
  ['MANAGER', 'Gestor', 'Acompanha a operação das unidades atribuídas.'],
  ['CASHIER', 'Caixa', 'Atua no atendimento das unidades atribuídas.'],
  ['KITCHEN', 'Cozinha', 'Atua na produção das unidades atribuídas.'],
]

export function TeamPage() {
  const business = useBusiness()
  const organizationId = business.organizationId
  const canRead = business.can('membership.read')
  const canUpdate = business.can('membership.update')
  const canSuspend = business.can('membership.suspend')
  const [members, setMembers] = useState<MemberAccess[]>([])
  const [query, setQuery] = useState('')
  const [role, setRole] = useState('ALL')
  const [status, setStatus] = useState('ALL')
  const [editing, setEditing] = useState<MemberAccess | null>(null)
  const [suspending, setSuspending] = useState<MemberAccess | null>(null)
  const [message, setMessage] = useState('')
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    if (!organizationId || !canRead) return
    const controller = new AbortController()
    listMembers(organizationId, controller.signal).then((result) => {
      if (controller.signal.aborted) return
      setMembers(result.ok && Array.isArray(result.body) ? result.body : [])
    })
    return () => controller.abort()
  }, [organizationId, canRead])

  const visible = members.filter((member) => {
    const text = `${member.displayName} ${member.role}`.toLocaleLowerCase('pt-BR')
    return (
      text.includes(query.trim().toLocaleLowerCase('pt-BR')) &&
      (role === 'ALL' || member.role === role) &&
      (status === 'ALL' || member.status === status)
    )
  })
  const active = members.filter((member) => member.status === 'ACTIVE').length

  async function save(
    member: MemberAccess,
    changes: { role: BusinessRole; status: MemberAccess['status']; unitIds: string[] },
  ) {
    if (!organizationId) return
    setSaving(true)
    const result = await updateMember(organizationId, member, changes)
    setSaving(false)
    if (!result.ok) {
      setMessage(
        result.status === 'conflict'
          ? 'Outra alteração chegou antes.'
          : 'Não foi possível atualizar o acesso.',
      )
      return
    }
    setMembers((current) =>
      current.map((item) => (item.id === result.body.id ? result.body : item)),
    )
    setEditing(null)
    setSuspending(null)
    setMessage('Acesso atualizado.')
  }

  return (
    <main>
      <PageContainer>
        <Heading as="h1" size="title">
          Equipe e acessos
        </Heading>
        <Text className="text-fg-muted">
          Papéis e unidades do vínculo atual. A autorização continua no servidor.
        </Text>
        <div className="grid gap-3 sm:grid-cols-4">
          <Metric label="Membros" value={String(members.length)} />
          <Metric label="Ativos" value={String(active)} />
          <Metric
            label="Gestores"
            value={String(members.filter((member) => member.role === 'MANAGER').length)}
          />
          <Metric
            label="Operação"
            value={String(
              members.filter((member) => member.role === 'CASHIER' || member.role === 'KITCHEN')
                .length,
            )}
          />
        </div>
        <div className="flex flex-wrap gap-3">
          <Input label="Buscar" value={query} onChange={(event) => setQuery(event.target.value)} />
          <label className="grid gap-1 text-sm font-medium">
            Papel
            <select
              aria-label="Filtrar por papel"
              className="min-h-11 rounded-2xl border border-border bg-surface px-3"
              value={role}
              onChange={(event) => setRole(event.target.value)}
            >
              <option value="ALL">Todos</option>
              <option value="OWNER">Proprietário</option>
              <option value="MANAGER">Gestor</option>
              <option value="CASHIER">Caixa</option>
              <option value="KITCHEN">Cozinha</option>
            </select>
          </label>
          <label className="grid gap-1 text-sm font-medium">
            Status
            <select
              aria-label="Filtrar por status"
              className="min-h-11 rounded-2xl border border-border bg-surface px-3"
              value={status}
              onChange={(event) => setStatus(event.target.value)}
            >
              <option value="ALL">Todos</option>
              <option value="ACTIVE">Ativo</option>
              <option value="SUSPENDED">Suspenso</option>
            </select>
          </label>
        </div>
        {message ? <Text>{message}</Text> : null}
        <ul className="grid gap-3">
          {visible.map((member) => (
            <li
              key={member.id}
              className="flex flex-wrap items-center gap-3 rounded-3xl border border-border bg-surface p-4"
            >
              <span
                aria-hidden="true"
                className="grid size-10 place-items-center rounded-full bg-primary text-sm font-semibold text-on-primary"
              >
                {initials(member.displayName)}
              </span>
              <div className="min-w-0 flex-1">
                <p className="font-medium">{member.displayName}</p>
                <p className="text-sm text-fg-muted">
                  {label(member.role)} ·{' '}
                  {member.scope === 'ORGANIZATION'
                    ? 'Organização'
                    : `${member.unitIds.length} unidade(s)`}
                </p>
              </div>
              <Badge tone={member.status === 'ACTIVE' ? 'success' : 'warning'}>
                {member.status === 'ACTIVE' ? 'Ativo' : 'Suspenso'}
              </Badge>
              {canUpdate && member.role !== 'OWNER' ? (
                <Button variant="secondary" onClick={() => setEditing(member)}>
                  Editar acesso
                </Button>
              ) : null}
              {canSuspend && member.role !== 'OWNER' ? (
                <Button variant="ghost" onClick={() => setSuspending(member)}>
                  {member.status === 'ACTIVE' ? 'Suspender' : 'Reativar'}
                </Button>
              ) : null}
            </li>
          ))}
        </ul>
        {visible.length === 0 ? (
          <Text className="text-fg-muted">Nenhum vínculo corresponde à busca.</Text>
        ) : null}
      </PageContainer>
      {editing ? (
        <EditAccess
          member={editing}
          units={business.units.status === 'ready' ? business.units.items : []}
          saving={saving}
          onClose={() => setEditing(null)}
          onSave={(changes) => save(editing, changes)}
        />
      ) : null}
      <ConfirmDialog
        open={suspending !== null}
        title={suspending?.status === 'ACTIVE' ? 'Suspender vínculo' : 'Reativar vínculo'}
        description="A próxima operação protegida usa o vínculo atual. Não é preciso sair e entrar de novo."
        confirmLabel={suspending?.status === 'ACTIVE' ? 'Suspender' : 'Reativar'}
        destructive={suspending?.status === 'ACTIVE'}
        loading={saving}
        onClose={() => setSuspending(null)}
        onConfirm={() => {
          if (!suspending) return
          void save(suspending, {
            role: suspending.role,
            status: suspending.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE',
            unitIds: suspending.unitIds,
          })
        }}
      />
    </main>
  )
}

function EditAccess({
  member,
  units,
  saving,
  onClose,
  onSave,
}: {
  member: MemberAccess
  units: Array<{ id: string; displayName: string }>
  saving: boolean
  onClose: () => void
  onSave: (changes: {
    role: BusinessRole
    status: MemberAccess['status']
    unitIds: string[]
  }) => void
}) {
  const [role, setRole] = useState<Exclude<BusinessRole, 'OWNER'>>(
    member.role === 'OWNER' ? 'MANAGER' : member.role,
  )
  const [selected, setSelected] = useState<string[]>(member.unitIds)
  return (
    <Modal
      open
      onClose={onClose}
      title="Editar acesso"
      description={member.displayName}
      dismissible={!saving}
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={saving}>
            Cancelar
          </Button>
          <Button
            loading={saving}
            onClick={() => onSave({ role, status: member.status, unitIds: selected })}
          >
            Salvar
          </Button>
        </>
      }
    >
      <div className="grid gap-3">
        {ROLES.map(([value, name, description]) => (
          <div
            key={value}
            className="grid grid-cols-[auto_1fr] gap-3 rounded-2xl border border-border p-3"
          >
            <input
              id={`papel-${value}`}
              type="radio"
              name="papel"
              value={value}
              checked={role === value}
              onChange={() => setRole(value)}
            />
            <label htmlFor={`papel-${value}`}>
              {name}
              <span className="block text-sm font-normal text-fg-muted">{description}</span>
            </label>
          </div>
        ))}
        <fieldset className="grid gap-2">
          <legend className="text-sm font-medium">Unidades</legend>
          {units.map((unit) => (
            <label
              key={unit.id}
              htmlFor={`unidade-${unit.id}`}
              className="flex items-center gap-2 text-sm"
            >
              <input
                id={`unidade-${unit.id}`}
                type="checkbox"
                checked={selected.includes(unit.id)}
                onChange={() =>
                  setSelected((current) =>
                    current.includes(unit.id)
                      ? current.filter((id) => id !== unit.id)
                      : [...current, unit.id],
                  )
                }
              />
              {unit.displayName}
            </label>
          ))}
        </fieldset>
      </div>
    </Modal>
  )
}

function Metric({ label, value }: { label: string; value: string }) {
  return (
    <section className="rounded-3xl border border-border bg-surface p-4">
      <p className="text-sm text-fg-muted">{label}</p>
      <p className="text-2xl font-semibold">{value}</p>
    </section>
  )
}

function label(role: BusinessRole) {
  if (role === 'OWNER') return 'Proprietário'
  return ROLES.find(([value]) => value === role)?.[1] ?? role
}

function initials(name: string) {
  const parts = name.trim().split(/\s+/).slice(0, 2)
  return parts.map((part) => part[0]?.toLocaleUpperCase('pt-BR') ?? '').join('') || '•'
}
