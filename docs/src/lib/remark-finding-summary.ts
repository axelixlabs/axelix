import type { Root, TableCell } from "mdast";
import { readFileSync } from "node:fs";

const severitySource = readFileSync(
    "../master/src/main/java/com/axelixlabs/axelix/master/domain/findings/Severity.java",
    "utf8",
);
const descriptions = new Map(
    Array.from(severitySource.matchAll(/\b[A-Z]+\(\s*(\d+),\s*"([^"]+)"\s*\)/g), ([, score, text]) => [score, text]),
);

function cellText(cell: TableCell) {
    const [child] = cell.children;
    return cell.children.length === 1 && child.type === "text" ? child.value : "";
}

/** Change only the HTML rendering so copied Markdown still contains the original finding table. */
export default function remarkFindingSummary() {
    return (tree: Root) => {
        for (const node of tree.children) {
            if (node.type !== "table" || node.children.length !== 2) continue;
            const [header, row] = node.children;
            if (header.children.map(cellText).join("|") !== "Category|Concern|Severity") continue;

            const [category, concern, severity] = row.children.map(cellText);
            const match = /^(\d+) \((.+)\)$/.exec(severity);
            const description = match && descriptions.get(match[1]);
            if (!match || !description) throw new Error(`Unknown finding severity: ${severity}`);

            node.data = {
                ...node.data,
                hName: "finding-summary",
                hProperties: { category, concern, score: Number(match[1]), label: match[2], description },
                hChildren: [],
            };
        }
    };
}
