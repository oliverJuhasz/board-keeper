import type { ReactNode } from "react"

/**
 * The top of a page: its title, a line about it, and optionally an icon on the left and a button on
 * the right. The title is usually text, and may be a link.
 */
export function PageHeader({
  icon,
  title,
  description,
  action,
}: {
  icon?: ReactNode
  title: ReactNode
  description: string
  action?: ReactNode
}) {
  return (
    <div className="flex items-start justify-between gap-4">
      <div className="flex min-w-0 items-start gap-3">
        {icon}
        <div className="space-y-1">
          <h1 className="font-heading text-xl font-semibold" data-testid="page-title">
            {title}
          </h1>
          <p className="text-muted-foreground" data-testid="page-description">
            {description}
          </p>
        </div>
      </div>
      {action}
    </div>
  )
}
