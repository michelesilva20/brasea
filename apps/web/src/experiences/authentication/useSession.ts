import { useEffect, useState } from 'react'
import { loadSession, type SessionSnapshot } from './session.ts'

export function useSession() {
  const [session, setSession] = useState<SessionSnapshot>({ status: 'loading' })
  useEffect(() => {
    let active = true
    loadSession()
      .then((value) => {
        if (active) setSession(value)
      })
      .catch(() => {
        if (active) setSession({ status: 'error' })
      })
    return () => {
      active = false
    }
  }, [])
  return session
}
