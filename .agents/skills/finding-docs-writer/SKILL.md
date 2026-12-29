---
name: finding-docs-writer
description: Write, update, or review the user-facing documentation for an individual Axelix finding under docs/content/docs/findings/. Use when asked to document an AXLX ID, a named finding, or a flagged setting or mapping, including requests to improve its production example, rationale, or fix.
---

# Write an Axelix finding

**Axelix detects misconfigurations and anti-patterns at runtime.** Write for someone whose service is
already running. Show why the finding matters even while the application continues to serve traffic or
process jobs. A failure that prevents startup cannot explain the value of a runtime finding.

Explain what the finding means, when Axelix reports it, and how to fix the underlying problem.
The reader should understand the production risk without running the example. Keep reproduction
steps, test fixtures, and instructions to rerun the scenario out of the page.

**Use as little detail as possible and as much as necessary.** Keep only the prose, code, configuration,
and tables needed to explain the trigger, cause, production impact, and safe fix. Choose the simplest
example that remains realistic. If two beans explain the cycle, omit the controller that calls them.
Keep the initialization order when it determines whether the bug occurs.

Read [AXLX-1010](references/axlx-1010.md) and [AXLX-1103](references/axlx-1103.md) as examples of
the level of detail to aim for in **every finding**. AXLX-1010 traces a password from a signup
request to an error response and explains how it can reach the logs. AXLX-1103 shows why a cleanup
job that deletes exactly the right data can still issue thousands of SQL statements.

Give readers enough context to explain what the developer intended, what happens at runtime,
why the result can look correct despite the problem, and how the fix preserves the intended behavior.
They should be able to follow each step without guessing how one leads to the next.

Keep the entire page independent of the Axelix UI. Screens change frequently. Omit navigation instructions,
control names, screenshots, and links that explain where to view the finding. Remove these from the finding
you update, even if neighboring pages still use them. Ground the explanation in the application's
code, configuration, logs, or observable behavior.

## Establish the facts

1. Read [What is a finding?](../../../docs/content/docs/findings/what-is-a-finding.mdx). Find the ID or title
   in `master/src/main/resources/axelix/findings/*.yaml`. For a property name, look up its ID in
   `DangerousPropertyValue` first. The catalog file gives the category. The entry gives the stable ID,
   title, concern, severity score, and rationale. Resolve ambiguous matches before writing. Never assign an
   ID or estimate a severity.
2. Trace the check and its tests in `master/` or `sbs/`. Search by property, annotation, or behavior if the ID
   only appears in the catalog. For configuration, start with `DangerousPropertyValue` and
   `DefaultPropertiesFindingsAnalyzer`. Check what counts as an effective value and what the analyzer skips.
3. Separate **what Axelix observes** from **what the application does**. Verify the mechanism against the
   relevant framework version's source or official documentation. A setting can enable an operation without
   running it. If you can only verify the catalog entry, describe the condition it represents and flag
   the missing evidence for automatic detection in your handoff.

## Write the page

Read the existing `docs/content/docs/findings/<category>/axlx-NNNN.mdx` if present and a nearby page in the
same category. Use the sidebar spelling (`spring_boot.yaml` maps to `spring-boot/`). Keep updates focused.
For site edits, follow the [Fumadocs mechanics](../docs-writer/references/fumadocs.md) for MDX, links, tabs,
and build checks. Register new pages in the category sidebar in ID order.

Follow the user's locale scope. By default, use the languages already published for this section.
Check the section's sidebar files and neighbouring pages. Findings currently publish in English only.
When translations are requested or maintained, use [axelix-localization](../axelix-localization/SKILL.md)
on the reviewed English page for each target locale. Keep the finding ID, severity and code unchanged.
Check that each translated page is reachable through its localized sidebar.

- **Frontmatter and lead.** Use `AXLX-NNNN. Catalog title` and a plain-text description naming the consequence.
  Define the problem and state the exact condition under which Axelix reports it. Include exceptions
  that change the diagnosis. Use release notices only when verified.
- **Why it matters.** Directly under the heading, write `**TL;DR**` followed by one short sentence
  explaining the general runtime risk. Preserve conditions that change the outcome and use “can”
  for a risk that depends on the application's behavior.
  Follow with the category, concern, and severity table, including the score and label such as `2 (Low)`,
  then one concrete production example.
- **What to change.** Give the smallest safe change at the source of the problem. Include any prerequisite
  that keeps the fix safe, such as migrating existing rows before changing an enum mapping. Show Spring
  configuration in matching properties and YAML tabs. Explain briefly why the change prevents the
  consequence, then stop.
- **See also.** Link to `../what-is-a-finding.mdx#anatomy-of-an-axelix-finding` and only the related pages
  that help diagnose or resolve this finding.

### Make the subtitle and TL;DR stand on their own

The frontmatter `description` appears as the page subtitle. Read it without the title or body.
It should tell readers what can go wrong and help them decide whether to read on. Name the
technical cause and consequence. Save the example's business scenario, such as a webhook retry,
for the explanation below the table.

- How reordering Java enum constants can change the meaning of existing database rows.
- How logging an entity can trigger queries for data the application never requested.

Read the TL;DR on its own too. State the risk directly and keep the conditions that make it possible.

- **TL;DR** When rows store enum positions, reordering constants can silently change the meaning of existing rows.
- **TL;DR** Deleting one parent can make Hibernate load every child into memory and delete them one by one.

## Show the cause and the fix

For each finding, ask what the reader would otherwise have to reconstruct in their head. When a snippet
makes the problem easier to recognize, show the offending lines in **Why it matters** and the corrected
lines in **What to change**. Pick the form that exposes the cause.

- For a dependency cycle, show both injection points and the code that uses the incomplete state.
  For a mapping issue, show the relevant field and annotations.
- For a configuration issue, show the actual key and value. Keep the triggering setting clearly separate
  from the recommended configuration. Use the site's Spring configuration tabs for copyable settings.
- If the effect is easiest to see in query output, a log line, or a small before-and-after table, show it
  next to the explanation. Skip code that adds no information, such as a build file for a support deadline.

Use language-tagged fences and consistent names. Omit code needed solely to make the snippet runnable.

If a snippet could be mistaken for something else, label it. When a value changes names or moves between
layers, explain the connection. Stop once the reader can follow the input through to the consequence.

Verify the behavior and fix yourself using the same inputs. Run the example when practical, using
disposable data for destructive operations. Keep test setup and results in your review notes. Include
an observed result on the page only when it helps explain the impact.

### Format every snippet for the reader

Follow the language's formatting conventions in both the problem and the fix. Keep indentation consistent,
wrap long lines at natural breaks, and preserve whitespace when shortening an example.

For Java, indent with four spaces. Leave one blank line after the class opening brace and between
members, including adjacent fields. Put each annotation on its own line directly above the declaration.
Use [the bean cycle example](../../../docs/content/docs/findings/spring-boot/axlx-1201.mdx#what-to-change)
as a formatting reference. Check the rendered snippets for lost indentation or blank lines.

## Show the impact while the service is running

Build the example around a production operation that still appears to work. Explain what succeeds, what
condition exposes the problem, and how the underlying mechanism leads to a specific consequence. Show why
a routine check would miss it. For example, a request can return the right data while issuing a query per
row. An unbounded cache can keep lookups fast while retaining more heap with every new key. A shipping
calculator can quote the right price for most customers while undercharging one region.

When initialization matters, follow its effects into later requests or jobs. For a bean cycle, show how
one bean can retain incomplete state from another and use it after startup. Omit examples that end with
the application failing to launch. If the evidence supports only a startup failure, flag that gap to the
user instead of inventing a runtime consequence.

Use a documented incident or behavior supported by code, tests, or upstream sources. Cite the source
for a real incident. Otherwise, trace the production operation from the triggering condition to the
observable result.
Skip toy projects, invented outages, unsupported measurements, and claims that Axelix witnessed the consequence.

### Example for AXLX-1004 (properties excerpt)

Axelix flags `spring.jpa.show-sql` when its effective value is `true`.

> **TL;DR** Hibernate writes SQL directly to standard output, bypassing the application's logging system.
>
> After investigating a slow checkout, you restore the SQL logger to `INFO`. The service still runs with
> these settings.
>
> ```properties
> spring.jpa.show-sql=true
> logging.level.org.hibernate.SQL=INFO
> ```
>
> The next checkout still prints SQL in the container console. With `spring.jpa.show-sql=true`, Hibernate writes
> statements directly to standard output. Every query still costs a console write. The application's log
> levels, filters, and formatting rules have no effect on those lines.
>
> A collector that reads container stdout can still pick up those lines. A collector that reads only
> the file written by your application logger misses them. An empty search in the central logs alone
> cannot confirm that SQL output stopped.
>
> Disable direct SQL output in the active configuration.
>
> ```properties
> spring.jpa.show-sql=false
> ```
>
> Hibernate stops writing directly to stdout. For temporary diagnostics, set `org.hibernate.SQL` to
> `DEBUG` and restore its previous level afterward.

Keep the example about the direct output path. Hibernate can also send statements through the SQL logger.
Logging bound parameter values is a separate finding (`AXLX-1005`). See Hibernate's
[SqlStatementLogger](https://github.com/hibernate/hibernate-orm/blob/6.6/hibernate-core/src/main/java/org/hibernate/engine/jdbc/spi/SqlStatementLogger.java).

## Require independent peer review for each finding

After writing or updating each finding, launch a separate reviewer subagent with a fresh context
(`fork_turns: "none"` where supported). Give it the page path or draft, the intended audience, and the
questions below. Let it inspect the sources independently. Keep the author's rationale and desired verdict
out of the initial request. Reviewers report findings only. They do not edit the page or launch reviewers.

Ask the reviewer to challenge both the finding and the example.

- Can you understand the subtitle and the TL;DR independently? Would each still explain the risk
  accurately if you replaced the example with a different use case?
- Can the reported condition occur in a running production service? What evidence supports the trigger,
  the required configuration, and the claimed impact? Could framework defaults prevent this scenario?
- Would a team plausibly write this code or deploy these settings? Why? A passing reproduction proves
  the behavior is possible. It cannot establish that the example reflects how teams build applications.
- What still works, which input or workload exposes the problem, and why would a routine check miss it?
  Can the reader understand the impact and fix without running the example or using the Axelix UI?
  Flag unnecessary setup or testing instructions. Direct requests for evidence to the author.
- What can the author remove without weakening the explanation or making the example unrealistic?
  Where has brevity left the reader guessing about a necessary condition or step?

Require a reasoned verdict. For each objection, identify the passage, evidence or counterexample, and
what needs to change. Distinguish a weak example from a finding with no credible runtime consequence.

- **REVISE** — Check the objections against the evidence. Correct the page or replace a contrived example.
  Rerun affected checks and send the full revised page back to the same reviewer. If you disagree, provide
  evidence for reconsideration. Repeat until the reviewer explicitly approves the current version.
- **UNSUPPORTED** — Investigate the missing evidence. If the underlying runtime risk remains unjustified,
  report the objection to the user and mark the page unapproved. Never invent a scenario to secure approval.
  If you find supporting evidence, revise the page and return it to the reviewer.
- **APPROVED** — Finish only when the reviewer explains why the runtime risk and example are credible
  and the final page passes verification. Resubmit any subsequent edits for review.

If independent review is unavailable or a disagreement cannot be resolved with available evidence,
report the outstanding issue and leave the page unapproved. Self-review cannot substitute for approval.
In the handoff, summarize the verdict, substantive objections and changes, sources, checks, and any gaps.
