import { cn } from "cn"
import { useRef, useState } from "react"
import { useTranslation } from "react-i18next"
import { Link } from "react-router"
import type { RulebookSection } from "@/api/client"
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog"

/** How far down the screen a heading may be for its section to count as the one being read. */
const READING_LINE = 100

/** The section being read: the last one whose heading is at the top of the screen, or above it. */
function currentSection(sections: RulebookSection[]) {
  return sections.findLast((section) => {
    const heading = document.getElementById(section.key)
    return heading && heading.getBoundingClientRect().top <= READING_LINE
  })?.key
}

/** A Rulebook's contents, each a link to its section, opened at the section being read. */
export function ContentsDialog({
  sections,
  path,
  onClose,
}: {
  sections: RulebookSection[]
  path: string
  onClose: () => void
}) {
  const { t } = useTranslation()
  const [current] = useState(() => currentSection(sections))
  const currentLink = useRef<HTMLAnchorElement>(null)
  const chosen = useRef<string>(undefined)
  const outermost = Math.min(...sections.map((section) => section.level))

  return (
    // "trap-focus" keeps the keyboard inside, like any dialog, but doesn't hold the page still
    // behind it: a page that is held jumps back to where it was once the dialog closes.
    <Dialog open modal="trap-focus" onOpenChange={(open) => !open && onClose()}>
      <DialogContent
        className="max-h-[85svh] grid-rows-[auto_minmax(0,1fr)] sm:max-w-md"
        // The keyboard starts at the section being read, which also brings it into sight.
        initialFocus={() => {
          currentLink.current?.scrollIntoView({ block: "center" })
          return currentLink.current ?? true
        }}
        // Focus goes to the chosen section, or else back to the button that opened the contents.
        finalFocus={() => (chosen.current && document.getElementById(chosen.current)) || true}
      >
        <DialogHeader>
          <DialogTitle>{t("rulebooks.contents")}</DialogTitle>
        </DialogHeader>
        <nav aria-label={t("rulebooks.contents")} className="-mx-2 overflow-y-auto">
          <ul data-testid="contents">
            {sections.map((section) => (
              <li key={section.key}>
                <Link
                  ref={section.key === current ? currentLink : undefined}
                  to={`${path}#${encodeURIComponent(section.key)}`}
                  onClick={() => {
                    chosen.current = section.key
                    onClose()
                  }}
                  aria-current={section.key === current ? "location" : undefined}
                  style={{ paddingLeft: `${0.5 + section.level - outermost}rem` }}
                  className={cn(
                    "flex items-baseline justify-between gap-3 rounded-md py-1.5 pr-2 outline-none hover:bg-accent focus-visible:ring-2 focus-visible:ring-ring aria-[current]:bg-accent",
                    section.level > outermost + 1 && "text-muted-foreground",
                  )}
                  data-testid="contents-link"
                >
                  <span>{section.heading}</span>
                  {section.page && (
                    <span className="shrink-0 text-xs text-muted-foreground tabular-nums">
                      {section.page}
                    </span>
                  )}
                </Link>
              </li>
            ))}
          </ul>
        </nav>
      </DialogContent>
    </Dialog>
  )
}
