/**
 * Marks an Axelix Enterprise feature: a page (`enterprise: true` in its frontmatter) or a part of an article.
 * Styled after `HealthStatusBadge` in master/front-end, in its `yellow` palette.
 *
 * TODO: custom — no built-in Fumadocs badge component.
 */
export const EnterpriseChip = () => (
    <span className="inline-flex shrink-0 rounded-[5px] border border-[#fde68a] bg-[#fefbe8] px-[7px] py-px text-xs font-semibold whitespace-nowrap text-[#854a0e] dark:border-[#fde047]/30 dark:bg-[#fde047]/10 dark:text-[#fde047]">
        Enterprise
    </span>
);
