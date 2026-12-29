# Pre-release OSS support catalog check

Run this check on the release branch even when the release diff touches neither catalog.
Upstream support can change independently of Axelix. Enumerate every YAML manifest under
`master/src/main/resources/axelix/` in the two directories below. Check current upstream sources
online and apply verified corrections directly to the manifests in the housekeeping diff.

## Platform release lines — `platforms/*.yaml`

- Check Spring Boot, Spring Framework and each JDK distribution against their own release announcements
  and support policies. Start with links in the manifests. Use endoflife.date as a cross-check.
- Add missing generally available lines, keeping Spring minors (`X.Y.x`) and JDK feature releases
  (`"21"`) in the existing order. Retain historical lines.
- Verify `releasedAt`, `ossSupportEndsAt` and, where applicable, `commercialSupportEndsAt` separately.
  Revisit projected dates. Leave unknown dates unset and never substitute paid support for free updates.
  Axelix derives support from the dates, so an elapsed deadline alone requires no edit.

## Library projects — `software-projects/*.yaml`

Run both passes before every minor and patch release, even if the first pass finds no changes.

### 1. Track status changes

- Check each project's `reference.url`, maintainer notices, repository and release history. Assess the
  project as a whole, since one project can own many Maven coordinates.
- Compare the recorded status with current evidence. Apply confirmed transitions in either direction,
  including resumed development. Check effective dates so a future shutdown stays distinct from a
  project that has already stopped receiving fixes.
- Follow `SupportStatus.java` on this branch. Use `ACTIVE` for ongoing development, `MAINTENANCE` for
  critical fixes only, `DORMANT` for prolonged inactivity without a declaration, and `SUNSET` for
  confirmed discontinuation. Inactivity alone cannot establish end of life.
- Keep `status`, `summary`, `reference` and `succession` consistent. Omit succession for active projects.
  Preserve stable IDs and check that each `groupId:artifactId` belongs to only one project.

### 2. Find and add missing projects

- Search across the Java and Spring ecosystems for maintenance-mode announcements, discontinued
  libraries, archived repositories and migration guides. Review news since the previous release on
  this line and look for older omissions among widely used libraries, including Spring Boot BOMs
  and playground dependencies.
- Confirm each candidate's current status with upstream sources. Check for renamed projects, moved
  repositories and end-of-life notices that apply to only one version line.
- Search all manifests by name, aliases and Maven coordinates. Extend an existing project's coordinates
  if it already covers the library. Otherwise **add every verified missing project** in maintenance
  mode (`MAINTENANCE`) or discontinued (`SUNSET`) to the appropriate ecosystem YAML in this release.
  Include a unique lower-kebab-case `id`, `name`, versionless `coordinates`, `status`, `summary`,
  `succession` and an upstream `reference`. Check coordinate ownership again after additions.

## Verification and release summary

Run from the repository root. The API test exercises both shipped catalogs.

```bash
./gradlew :master:test --tests 'com.axelixlabs.axelix.master.service.ecosystem.*' --tests '*DependenciesApiTest'
```

Update test expectations only where verified upstream changes invalidate them, then rerun the tests.
Report the check date, coverage and changes for each catalog, links supporting changes, and test results.
List library transitions as `project: OLD → NEW` and new entries as `project: NEW_STATUS` separately.
Summarize where you searched for missing projects even when none qualified for inclusion.
Say explicitly when a catalog is current. If evidence conflicts or is unavailable, leave the affected
values unchanged and list the unresolved entries. Flag incomplete checks or failed tests before declaring readiness.
