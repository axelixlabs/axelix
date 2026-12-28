import { ArrowDown, Clock3 } from "lucide-react";

const meterColors = [
    "bg-slate-500 dark:bg-blue-200",
    "bg-blue-600 dark:bg-blue-400",
    "bg-yellow-600 dark:bg-yellow-200",
    "bg-orange-600 dark:bg-amber-400",
    "bg-red-600 dark:bg-red-300",
];

type FindingSummaryProps = {
    category: string;
    concern: string;
    score: number;
    label: string;
    description: string;
};

export function FindingSummary({ category, concern, score, label, description }: FindingSummaryProps) {
    return (
        <div className="not-prose @container my-6 overflow-hidden rounded-lg border border-fd-border text-sm">
            <dl className="grid gap-4 p-4 @xs:grid-cols-2 @min-[38rem]:grid-cols-[1fr_1fr_1.2fr] @min-[38rem]:gap-0 @min-[38rem]:px-0 @min-[38rem]:py-5">
                <div className="@min-[38rem]:px-6">
                    <dt className="text-fd-muted-foreground">Where to look</dt>
                    <dd className="mt-1 text-base font-semibold">{category}</dd>
                </div>
                <div className="@min-[38rem]:border-s @min-[38rem]:px-6">
                    <dt className="text-fd-muted-foreground">What’s at risk</dt>
                    <dd className="mt-1 text-base font-semibold">{concern}</dd>
                </div>
                <div className="col-span-full flex flex-wrap items-center justify-between gap-1 border-t pt-3 @min-[38rem]:col-auto @min-[38rem]:block @min-[38rem]:border-s @min-[38rem]:border-t-0 @min-[38rem]:px-6 @min-[38rem]:pt-0">
                    <dt className="text-fd-muted-foreground">Severity</dt>
                    <dd className="flex items-center gap-2 text-base font-semibold @min-[38rem]:mt-1">
                        <span className="flex gap-0.5" aria-hidden="true">
                            {meterColors.map((color, index) => (
                                <span
                                    key={color}
                                    className={`h-4 w-1.5 rounded-xs ${index < score ? meterColors[score - 1] : "bg-zinc-200 dark:bg-zinc-600"}`}
                                />
                            ))}
                        </span>
                        {label}
                        <span className="text-sm font-normal text-fd-muted-foreground">{score}/5</span>
                    </dd>
                </div>
            </dl>
            <div className="flex flex-wrap items-center justify-between gap-2 border-t bg-fd-muted/50 px-4 py-3 font-medium @min-[38rem]:px-6">
                <span className="flex items-center gap-2">
                    <Clock3 className="size-4 shrink-0" aria-hidden="true" />
                    {description}
                </span>
                <a className="inline-flex items-center gap-1 text-fd-primary hover:underline" href="#what-to-change">
                    What to change
                    <ArrowDown className="size-4" aria-hidden="true" />
                </a>
            </div>
        </div>
    );
}
