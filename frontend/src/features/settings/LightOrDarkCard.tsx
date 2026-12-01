import { useState } from "react"
import { useTranslation } from "react-i18next"
import { RadioField } from "@/components/RadioField"
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card"
import { chooseLightOrDark, chosenLightOrDark, type LightOrDark } from "@/lib/lightOrDark"

/** Whether Board Keeper is shown light or dark on this device. A choice applies at once. */
export function LightOrDarkCard() {
  const { t } = useTranslation()
  // The choice is kept outside React, in the browser's storage. useState holds a copy for
  // drawing the radio buttons; it is read from storage only when the card first appears.
  const [choice, setChoice] = useState(chosenLightOrDark)

  const choose = (chosen: LightOrDark) => {
    chooseLightOrDark(chosen)
    setChoice(chosen)
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle>{t("settings.lightOrDark.title")}</CardTitle>
        <CardDescription>{t("settings.lightOrDark.hint")}</CardDescription>
      </CardHeader>
      <CardContent>
        <RadioField
          legend={t("settings.lightOrDark.title")}
          legendHidden
          value={choice}
          onChange={choose}
          options={[
            { value: "light", label: t("settings.lightOrDark.light") },
            { value: "dark", label: t("settings.lightOrDark.dark") },
            { value: "device", label: t("settings.lightOrDark.device") },
          ]}
          testId="light-or-dark"
        />
      </CardContent>
    </Card>
  )
}
