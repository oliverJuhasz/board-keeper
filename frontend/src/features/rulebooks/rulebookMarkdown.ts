import type { Parent, Root, RootContent } from "mdast"
import type { RulebookSection } from "@/api/client"

// Two plugins for remark, the Markdown parser inside react-markdown. It reads a text into a tree
// of headings, paragraphs and so on ("mdast"), which a plugin may change before it is drawn.
// "hName" and "hProperties" say which HTML element and attributes a part of the tree becomes.

/** Where a printed page starts: <a id="page-12"></a>. In a line of text, the two tags come apart. */
const PAGE_START = /^<a\s+id="page-([^"]+)"\s*>(\s*<\/a>)?$/
const LINE_BREAK = /^<br\s*\/?>$/i

/**
 * Understands the only two pieces of HTML that Rulebooks use: the mark where a printed page
 * starts, and a line break. react-markdown shows any other HTML as the text it is written in, so a
 * Rulebook can't bring scripts or styles into the page.
 */
export function remarkRulebookHtml() {
  return (tree: Root) => replaceHtml(tree)
}

function replaceHtml(parent: Parent) {
  const children: RootContent[] = []
  let insidePageStart = false
  for (const child of parent.children) {
    if (child.type === "html") {
      const page = PAGE_START.exec(child.value)
      if (page) {
        // An empty <span id="page-12">, which RulebookText draws as "Page 12".
        children.push({
          type: "emphasis",
          children: [],
          data: { hName: "span", hProperties: { id: `page-${page[1]}` } },
        })
        insidePageStart = !page[2]
        continue
      }
      if (insidePageStart && child.value === "</a>") {
        insidePageStart = false
        continue
      }
      if (LINE_BREAK.test(child.value)) {
        children.push({ type: "break" })
        continue
      }
    }
    if ("children" in child) {
      replaceHtml(child)
    }
    children.push(child)
  }
  parent.children = children
}

/**
 * Gives every heading the key of its section as its id, for links to lead to. The keys come from
 * the API rather than being worked out again here, so that they are always the same. The API lists
 * the sections in the order of the text. What stands before the first heading is a section too, if
 * there is anything: then the list has one more than the text has headings.
 */
export function remarkSectionIds(sections: RulebookSection[]) {
  return (tree: Root) => {
    // Only headings of the text itself: one inside a quotation or a list starts no section.
    const headings = tree.children.filter((node) => node.type === "heading")
    const beforeHeadings = sections.length - headings.length
    headings.forEach((heading, index) => {
      heading.data = { hProperties: { id: sections[index + beforeHeadings]?.key } }
    })
  }
}
