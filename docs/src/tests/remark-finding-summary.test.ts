import { remark } from "remark";
import remarkGfm from "remark-gfm";
import { describe, expect, it } from "vitest";

import remarkFindingSummary from "../lib/remark-finding-summary";

const processor = remark().use(remarkGfm);
const header = "| Category | Concern | Severity |\n|---|---|---|";

describe("remarkFindingSummary", () => {
    it.each([
        [1, "Informational", "Worth knowing. No action is required."],
        [2, "Low", "Address when convenient."],
        [3, "Moderate", "Plan remediation."],
        [4, "High", "Prioritize remediation."],
        [5, "Critical", "Requires immediate attention."],
    ])("renders the description for score %i and preserves the Markdown", (score, label, description) => {
        // given.
        const tree = processor.parse(`${header}\n| Configuration | Security | ${score} (${label}) |`);
        const markdown = processor.stringify(tree);

        // when.
        remarkFindingSummary()(tree);

        // then.
        expect(tree.children[0].data).toEqual({
            hName: "finding-summary",
            hProperties: { category: "Configuration", concern: "Security", score, label, description },
            hChildren: [],
        });
        expect(processor.stringify(tree)).toBe(markdown);
    });

    it.each([
        "| Score | Severity | When to act |\n|---|---|---|\n| 3 | Moderate | Plan a fix. |",
        `${header}\n| JPA | Performance | 3 (Moderate) |\n| Spring Boot | Reliability | 2 (Low) |`,
    ])("leaves other tables unchanged", (markdown) => {
        // given.
        const tree = processor.parse(markdown);
        const original = structuredClone(tree);

        // when.
        remarkFindingSummary()(tree);

        // then.
        expect(tree).toEqual(original);
    });

    it.each(["6 (Critical)", "High"])("rejects an invalid severity %s", (severity) => {
        // given.
        const tree = processor.parse(`${header}\n| Configuration | Security | ${severity} |`);

        // when.
        const transform = () => remarkFindingSummary()(tree);

        // then.
        expect(transform).toThrow(Error);
    });
});
