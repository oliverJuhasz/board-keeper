import { CheckIcon, CopyIcon } from "lucide-react"
import { useId, useState } from "react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { Field, FieldLabel } from "@/components/ui/field"
import { Input } from "@/components/ui/input"

/**
 * Where an AI agent finds Board Keeper's MCP server, and how it signs in there: with one of the
 * Account's API Keys (ADR 0025). The address is made from this page's own, so it is the one
 * people reach Board Keeper at, whatever proxy is in front of it.
 */
export function McpServerAddress() {
  const { t } = useTranslation()
  const fieldId = useId()
  const [copied, setCopied] = useState(false)
  const address = `${window.location.origin}/mcp`

  async function copy() {
    await navigator.clipboard.writeText(address)
    setCopied(true)
  }

  return (
    <section className="space-y-3 border-t pt-4" data-testid="mcp-server">
      <h3 className="font-medium">{t("settings.apiKeys.agent.title")}</h3>
      <p className="text-sm text-muted-foreground">{t("settings.apiKeys.agent.description")}</p>
      <Field>
        <FieldLabel htmlFor={fieldId}>{t("settings.apiKeys.agent.address")}</FieldLabel>
        {/* Side by side where there is room; on a phone, the button goes under the address. */}
        <div className="flex flex-col gap-2 sm:flex-row">
          <Input
            id={fieldId}
            readOnly
            value={address}
            className="font-mono"
            data-testid="mcp-address"
            onFocus={(event) => event.target.select()}
          />
          <Button
            variant="outline"
            onClick={() => void copy()}
            data-testid="copy-mcp-address"
            className="shrink-0 self-start sm:self-auto"
          >
            {copied ? <CheckIcon /> : <CopyIcon />}
            {copied ? t("link.copied") : t("settings.apiKeys.agent.copy")}
          </Button>
        </div>
      </Field>
      <p className="text-sm text-muted-foreground">{t("settings.apiKeys.agent.howToConnect")}</p>
    </section>
  )
}
