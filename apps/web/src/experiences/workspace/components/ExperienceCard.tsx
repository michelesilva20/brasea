import { Badge, Card, CardContent } from '@brasea/ui'
import { Link } from 'react-router'
import { availabilityLabel, rememberDestination, type ResolvedExperience } from '../catalog.ts'
import { experienceIcon } from '../navigation-icons.tsx'

export function ExperienceCard({ experience }: { experience: ResolvedExperience }) {
  const openable = experience.availability === 'AVAILABLE' && Boolean(experience.destination)
  const label = availabilityLabel(experience.availability)
  const body = (
    <CardContent className="flex h-full flex-col gap-3 px-5 py-5">
      <span aria-hidden="true" className="text-primary">
        {experienceIcon(experience.id)}
      </span>
      <h3 className="m-0 text-base font-semibold">{experience.displayName}</h3>
      <span className="text-sm leading-snug text-fg-muted">{experience.description}</span>
      <Badge tone={openable ? 'brand' : 'neutral'} className="mt-auto w-fit">
        {label}
      </Badge>
    </CardContent>
  )

  if (openable && experience.destination) {
    return (
      <Link
        to={experience.destination}
        onClick={() => rememberDestination(experience.id)}
        className="brasea-halo-focus block h-full rounded-panels text-fg no-underline"
      >
        <Card variant="interactive" as="div" className="h-full">
          {body}
        </Card>
      </Link>
    )
  }

  return (
    <Card variant="informational" as="article" aria-disabled="true" className="h-full">
      {body}
    </Card>
  )
}
