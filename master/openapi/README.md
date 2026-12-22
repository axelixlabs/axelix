# OpenAPI-first API models for Axelix Master

The documents in this directory are the single source of truth for the external API contracts of
Axelix Master. The Gradle convention plugin `buildSrc/src/main/kotlin/master-openapi.gradle.kts`
(applied by `master/build.gradle.kts`) generates both the backend Java models and the front-end
TypeScript models from them, so the two sides of the wire never drift apart.

Currently, the following documents are maintained:

| Document                 | Java package                                          | TypeScript destination             |
|--------------------------|-------------------------------------------------------|------------------------------------|
| `mcp-tools-feed.yaml`    | `com.axelixlabs.axelix.master.api.external.response.mcp` | `master/front-end/src/models/generated/mcp` |

## What is generated per document

For each `<bundle>` (the YAML file name without extension, e.g. `mcp-tools-feed`) the plugin
registers:

- `openApiGenerate<Pascal>` - generates the Java models into
  `master/build/generated/openapi/<bundle>`. The generated directory is wired into the main source
  set, so every compile (including a clean build) regenerates and compiles them. The generated Java
  sources are never committed and are excluded from PMD. `@javax.annotation.Generated` is stripped
  right after generation.
- `openApiGenerate<Pascal>Typescript` - generates the TypeScript models into
  `master/build/generated/openapi-ts/<bundle>`.
- `sync<Pascal>Typescript` - copies the generated TypeScript model files into the checked-in
  destination (`master/front-end/src/models/generated/<name>`). The generated `index.ts` barrel is
  **not** synced; exports are listed explicitly in `master/front-end/src/models/index.ts`.
- `verify<Pascal>Typescript` - regenerates the TypeScript models and fails when the checked-in
  copies differ (content, file names, missing or extra files) from the generated ones. It runs as
  part of `:master:check`, so schema drift fails the normal build.

The generated TypeScript destination is committed because the front-end CI has no JDK/Gradle
available. The directory is ignored by ESLint and Prettier (`master/front-end/eslint.config.js` and
`master/front-end/.prettierignore`).

## Regenerating the models

Java models are regenerated automatically by every compile, so normally you only need:

```shell
# Regenerate and compile the backend Java models
./gradlew :master:compileJava
```

After editing `master/openapi/mcp-tools-feed.yaml`, refresh the checked-in TypeScript models:

```shell
# Regenerate and copy the TypeScript models into master/front-end/src/models/generated/mcp
./gradlew :master:syncMcpToolsFeedTypescript
```

Commit the YAML change together with the updated files under
`master/front-end/src/models/generated/mcp`. To check that the checked-in models are in sync
without modifying them (this is what `:master:check` and CI run):

```shell
./gradlew :master:verifyMcpToolsFeedTypescript
```

On drift the task fails and names the drifted files, e.g.:

```
Generated TypeScript models of 'mcp-tools-feed' drifted from the checked-in ones: [mcp-tool.ts].
Run './gradlew :master:syncMcpToolsFeedTypescript' and commit the result.
```

Line endings are normalized before the comparison, so a Windows checkout (CRLF) does not produce
false drift failures.

## Changing a schema (worked example)

Suppose a new `version` field is added to `McpToolFeedResponse`:

```yaml
    McpToolFeedResponse:
      type: object
      required:
        - tools
        - version
      properties:
        tools:
          type: array
          items:
            $ref: '#/components/schemas/McpTool'
        version:
          type: [string, 'null']
```

1. `./gradlew :master:compileJava` regenerates the Java model:
   `build/generated/openapi/mcp-tools-feed/.../mcp/McpToolFeedResponse.java` gains
   `JSON_PROPERTY_VERSION`, a `@Nullable String version` field, a fluent `version(@Nullable String)`
   setter and the corresponding getter.
2. `./gradlew :master:syncMcpToolsFeedTypescript` updates the checked-in TypeScript model:
   `master/front-end/src/models/generated/mcp/mcp-tool-feed-response.ts` gains
   `'version': string | null;`.
3. Reverting the YAML and re-running steps 1 and 2 removes the field from both languages.

## Adding another endpoint document

1. Create `master/openapi/<bundle>.yaml` (OpenAPI 3.1) describing the endpoint and its schemas.
2. Register the bundle in the two maps at the top of
   `buildSrc/src/main/kotlin/master-openapi.gradle.kts`:
   - `modelPackages`: `<bundle>` to the Java package that should contain the generated models, e.g.
     `"foo-bar" to "com.axelixlabs.axelix.master.api.external.response.foo"`.
   - `typescriptDestinations`: `<bundle>` to the destination relative to
     `master/front-end/src/models`, e.g. `"foo-bar" to "generated/foo"`.
3. Run `./gradlew :master:sync<Pascal>Typescript` (the task name uses the PascalCase form of the
   bundle: `foo-bar` becomes `FooBar`, so `:master:syncFooBarTypescript`). Export the generated
   models from `master/front-end/src/models/index.ts`.
4. Use the generated Java types from the configured package in the service/controller, and the
   TypeScript types from `@/models` in the front-end.
5. Run `./gradlew :master:check` and the front-end `npm run check`, and commit the YAML document
   together with the synced TypeScript models.

The plugin also excludes the generated Java package from PMD via the pattern
`**/response/mcp/**`; if a new document's Java package lives elsewhere and triggers PMD, extend the
exclusion in `buildSrc/src/main/kotlin/master-openapi.gradle.kts`.

## Nullability conventions

- `type: [string, 'null']` (or `[boolean, 'null']`) together with `required` produces a Java
  `@Nullable` field that is always serialized (present with a `null` value), and in TypeScript a
  required `prop: string | null` / `prop: boolean | null`.
- A required property without `'null'` produces a non-null Java field and a TypeScript required
  non-null property.
- `type: string` with `enum` produces a Java enum and a TypeScript `const` object plus union type
  alias (e.g. `McpToolStatus.Up` for `UP`).

## Notes

- Do not edit files under `master/front-end/src/models/generated/` by hand; change the YAML and
  re-run the sync task instead.
- Generated Java models live only in `master/build/generated/` and are recreated by every build.
- The generators are pinned in `buildSrc/build.gradle.kts` via
  `org.openapitools:openapi-generator-gradle-plugin` (7.25.0): Java uses the `java` generator with
  `resttemplate` library and Jackson serialization; TypeScript uses `typescript-axios` with
  separate model files.
