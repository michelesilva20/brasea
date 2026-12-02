import { createContext, useContext, useEffect, useState, type ReactNode } from 'react'
import { ensureProfile, readProfile, updateProfile, type ProfileSnapshot } from './profile.ts'

type ProfileActions = {
  snapshot: ProfileSnapshot
  ensure: () => Promise<void>
  save: (displayName: string) => Promise<ProfileSnapshot>
  reload: () => Promise<void>
}

const ProfileContext = createContext<ProfileActions | null>(null)

export function ProfileProvider({ children }: { children: ReactNode }) {
  const [snapshot, setSnapshot] = useState<ProfileSnapshot>({ status: 'loading' })

  async function reload() {
    setSnapshot(await readProfile())
  }

  useEffect(() => {
    const controller = new AbortController()
    readProfile(controller.signal).then((next) => {
      if (!controller.signal.aborted) setSnapshot(next)
    })
    return () => controller.abort()
  }, [])

  async function ensure() {
    setSnapshot({ status: 'loading' })
    setSnapshot(await ensureProfile())
  }

  async function save(displayName: string) {
    const etag = snapshot.status === 'ready' ? snapshot.etag : ''
    const next = await updateProfile(displayName, etag)
    if (next.status === 'conflict') {
      await reload()
    } else if (next.status === 'ready' || next.status === 'suspended') {
      setSnapshot(next)
    }
    return next
  }

  return (
    <ProfileContext.Provider value={{ snapshot, ensure, save, reload }}>
      {children}
    </ProfileContext.Provider>
  )
}

export function useProfile() {
  const value = useContext(ProfileContext)
  if (!value) throw new Error('O perfil só existe na área autenticada.')
  return value
}
