"use client";

import { cn } from "cn";
import { Popover, PopoverContent, PopoverTrigger } from "fumadocs-ui/components/ui/popover";
import { CircleQuestionMark } from "lucide-react";
import { type ReactNode, useState } from "react";

type ChipProps = {
    label: string;
    /** Explains the label; opens on hover, click and tap. */
    tooltip: ReactNode;
    /** Background and text colors of this kind of chip, for both themes. */
    className: string;
};

/**
 * Shared look and behavior of the chips that mark a page or a part of an article. Each kind of chip is a small
 * component on top of it, see `EnterpriseChip`.
 *
 * TODO: custom — no built-in Fumadocs badge or tooltip component. The tooltip is Fumadocs' popover opened on hover,
 * because a plain tooltip would not open on touch screens.
 */
export const Chip = ({ label, tooltip, className }: ChipProps) => {
    const [open, setOpen] = useState(false);

    return (
        <Popover
            open={open}
            onOpenChange={(nextOpen, { reason }) => {
                // A click on the chip must not hide the tooltip that hovering has just opened.
                if (nextOpen || reason !== "trigger-press") setOpen(nextOpen);
            }}
        >
            <PopoverTrigger
                openOnHover
                delay={100}
                className={cn(
                    "inline-flex shrink-0 cursor-help items-center gap-1.5 rounded-sm px-2 py-1 align-middle text-xs leading-4 font-semibold whitespace-nowrap",
                    className,
                )}
            >
                {label}
                <CircleQuestionMark className="size-3.5" aria-hidden="true" />
            </PopoverTrigger>
            <PopoverContent
                align="start"
                aria-label={label}
                className="w-max min-w-0 max-w-[min(36rem,calc(100vw-2rem))] rounded-md border-transparent bg-[#1f1f1f] px-3 text-white backdrop-blur-none dark:border-white/15 dark:bg-[#333333]"
            >
                {tooltip}
            </PopoverContent>
        </Popover>
    );
};
