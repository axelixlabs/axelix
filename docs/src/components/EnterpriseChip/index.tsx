"use client";

import { useI18n } from "fumadocs-ui/contexts/i18n";

import { Chip } from "@/components/Chip";
import { translate } from "@/lib/translate";

/** Marks an Axelix Enterprise feature: a page (`enterprise: true` in its frontmatter) or a part of an article. */
export const EnterpriseChip = () => {
    const { locale } = useI18n();
    const tooltip = translate(
        {
            en: "Available only in Axelix Enterprise. Requires an active Enterprise license.",
            ru: "Доступно только в Axelix Enterprise. Требуется активная Enterprise-лицензия.",
            fr: "Disponible uniquement dans Axelix Enterprise. Nécessite une licence Enterprise active.",
            de: "Nur in Axelix Enterprise verfügbar. Erfordert eine aktive Enterprise-Lizenz.",
            es: "Disponible solo en Axelix Enterprise. Requiere una licencia Enterprise activa.",
            tr: "Yalnızca Axelix Enterprise'da kullanılabilir. Etkin bir Enterprise lisansı gerektirir.",
        },
        locale,
    );

    return (
        <Chip
            label="Enterprise"
            tooltip={tooltip}
            className="bg-[#f8e8f8] text-[#861d86] dark:bg-[#e879e8]/15 dark:text-[#f0abf0]"
        />
    );
};
