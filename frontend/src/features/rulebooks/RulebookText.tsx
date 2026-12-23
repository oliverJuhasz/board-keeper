import { cn } from "cn"
import { memo, useMemo, type ReactNode } from "react"
import { useTranslation } from "react-i18next"
import Markdown, { type Components } from "react-markdown"
import remarkGfm from "remark-gfm"
import type { RulebookSection } from "@/api/client"
import { QuietLink } from "@/components/QuietLink"
import { TableCell, TableHead } from "@/components/ui/table"
import { remarkRulebookHtml, remarkSectionIds } from "./rulebookMarkdown"

/**
 * A Rulebook's Markdown, or a piece of it, drawn as a text to read. react-markdown makes React
 * elements of it, and "components" below says which component stands in for each HTML element.
 *
 * It is a "memo", which React draws again only when a prop changes: reading a thick Rulebook into
 * thousands of elements takes a moment.
 *
 * @param path the Rulebook's address, which links inside the text lead to
 * @param sections the Rulebook's sections, if this is all of it. Then links can lead to them. Left
 *     out for a piece in the search results, where two pieces could hold the same id.
 */
export const RulebookText = memo(function RulebookText({
  text,
  path,
  sections,
  className,
}: {
  text: string
  path: string
  sections?: RulebookSection[]
  className?: string
}) {
  const components = useMemo(() => componentsFor(path, sections !== undefined), [path, sections])

  return (
    // "wrap-break-word" keeps a long word from making the page wider than a phone.
    <div className={cn("space-y-4 leading-relaxed wrap-break-word", className)}>
      <Markdown
        remarkPlugins={[
          // Tables and the like, which GitHub added to Markdown ("GitHub Flavored Markdown").
          remarkGfm,
          remarkRulebookHtml,
          ...(sections ? [() => remarkSectionIds(sections)] : []),
        ]}
        components={components}
      >
        {text}
      </Markdown>
    </div>
  )
})

/**
 * Which component draws each HTML element that Markdown can turn into. An element that isn't here,
 * such as a paragraph, is drawn as it is.
 */
function componentsFor(path: string, withIds: boolean): Components {
  // The page's own title is the only heading of the first level, so each goes one level down.
  const heading = (Tag: "h2" | "h3" | "h4" | "h5" | "h6", size: string) =>
    function Heading({ id, children }: { id?: string; children?: ReactNode }) {
      return (
        <Tag
          id={id}
          // Can be given focus, though not with the Tab key: whoever follows a link to a section
          // carries on from there with the keyboard, and sees where they landed.
          tabIndex={-1}
          data-testid="rulebook-heading"
          // The margin keeps the heading clear of the bar at the top of the screen.
          className={cn(
            "-mx-1 scroll-mt-16 rounded-sm px-1 font-heading font-semibold outline-none not-first:mt-7 focus:bg-accent",
            size,
          )}
        >
          {children}
        </Tag>
      )
    }

  return {
    h1: heading("h2", "text-xl"),
    h2: heading("h3", "text-lg"),
    h3: heading("h4", "text-base"),
    h4: heading("h5", "text-sm"),
    h5: heading("h6", "text-sm text-muted-foreground"),
    h6: heading("h6", "text-sm text-muted-foreground"),
    ul: ({ children }) => <ul className="list-disc space-y-1 pl-5">{children}</ul>,
    ol: ({ start, children }) => (
      <ol start={start} className="list-decimal space-y-1 pl-6">
        {children}
      </ol>
    ),
    blockquote: ({ children }) => (
      <blockquote className="space-y-3 border-l-2 pl-4 text-muted-foreground">
        {children}
      </blockquote>
    ),
    hr: () => <hr className="my-6" />,
    code: ({ children }) => (
      <code className="rounded-sm bg-muted px-1 font-mono text-[0.9em]">{children}</code>
    ),
    pre: ({ children }) => (
      <pre className="overflow-x-auto rounded-md bg-muted p-3 text-sm">{children}</pre>
    ),
    // A wide table scrolls sideways by itself. "tabIndex" lets the arrow keys do that too.
    table: ({ children }) => (
      <div className="overflow-x-auto" tabIndex={0}>
        <table className="w-full text-sm">{children}</table>
      </div>
    ),
    tr: ({ children }) => <tr className="border-b">{children}</tr>,
    th: ({ style, children }) => (
      <TableHead style={style} className="h-auto py-2 align-bottom whitespace-normal">
        {children}
      </TableHead>
    ),
    td: ({ style, children }) => (
      <TableCell style={style} className="align-top whitespace-normal">
        {children}
      </TableCell>
    ),
    // Board Keeper has no pictures of Rulebooks, so what a picture shows is said instead.
    img: ({ alt }) => <>{alt}</>,
    a: ({ href = "", children }) => <RulebookLink {...{ href, path }}>{children}</RulebookLink>,
    // Only the start of a printed page is a span (rulebookMarkdown.ts).
    span: ({ id }) => <PageStart id={withIds ? id : undefined} page={id?.replace("page-", "")} />,
  }
}

function RulebookLink({
  href,
  path,
  children,
}: {
  href: string
  path: string
  children?: ReactNode
}) {
  if (href.startsWith("#")) {
    return (
      <QuietLink to={path + href} data-testid="section-link">
        {children}
      </QuietLink>
    )
  }
  if (/^https?:/.test(href)) {
    return (
      <a href={href} target="_blank" rel="noreferrer" className="underline underline-offset-4">
        {children}
      </a>
    )
  }
  // To a file beside the Rulebook, which Board Keeper doesn't have.
  return <>{children}</>
}

/** Says where a printed page starts, so that a page someone names can be found, also on paper. */
function PageStart({ id, page }: { id?: string; page?: string }) {
  const { t } = useTranslation()

  return (
    <span
      id={id}
      className="scroll-mt-16 text-xs font-medium text-muted-foreground"
      data-testid="page-start"
    >
      {t("rulebooks.page", { page })}
    </span>
  )
}
