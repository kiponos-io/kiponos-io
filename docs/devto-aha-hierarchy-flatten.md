---
main_image: https://iili.io/oAtk3PI.jpg
title: "Your Feature Profile Should Not Be a Copy of Staging — Parent Environments Flatten Into One Live Tree"
published: false
tags: java, springboot, devops, architecture
description: QA feature profiles used to be a pasted copy of staging. Kiponos now flattens a parent chain into one tree, so SDK get stays a local read and the child only stores what it overrides.
canonical_url: https://github.com/kiponos-io/kiponos-io/blob/master/docs/devto-aha-hierarchy-flatten.md
---

Friday, 16:40. The feature branch is supposed to talk to the staging database on port 5433. Checkout tests instead open `factory.db` on 5432. The row count is the factory seed, not the staging orders the QA lead prepared that morning.

The on-call engineer says the sentence that has ended every environment argument on this team:

> "Profiles do not inherit. If QA needs staging's host, copy the tree."

Someone did copy it, last quarter, into `application-feature-x.yml`. Then staging moved the host. The feature file did not. The one value the branch actually owned — port `5433` — lived in a laptop file CI never loaded. The jar that shipped to the QA namespace still had the factory host baked in at build time.

That is not an environment strategy. That is a scrapbook.

**A child profile should see the parent tree as one flat read, and store only the keys it truly owns.**

You can point `qa` / `feature-x` at its parent and change the port on the child while the process keeps running. The next `get` already has the staging host, the QA log level, and the feature port. No redeploy. No pasted YAML. No second copy to drift.

That is [Kiponos.io](https://kiponos.io).

## The problem — the copied tree

The hot path is a checkout authorization. It reads three strings on every request. Those strings were not supposed to be a release artifact.

```yaml
checkout:
  db:
    host: factory.db
    port: "5432"
  log:
    level: info
```

`host` decides which database the feature branch hits. `port` is the only knob the branch was allowed to change. `level` is how loud QA wants the same code to be. All three were copied into the feature profile because the team believed a profile is a closed folder.

Copying hurts on the hot path in a specific way. The request thread does not know the value is stale. It opens a pool to the factory host, logs at `info`, and uses port `5432`. The bug looks like an application bug. It is a frozen parent.

A later "sync from staging" script made it worse. It pasted staging's port back over `5433`. The feature branch lost the only override it had, and nobody could tell a local key from a copied one.

## What teams believe

| What teams say | What production does |
|----------------|----------------------|
| "A profile is a full copy, or it is empty" | Most keys are shared. A few are overrides |
| "Inheritance means the app walks parent files" | The request thread cannot afford a parent walk |
| "We will sync YAML when staging changes" | The sync overwrites the one local port |
| "The dashboard and the SDK should show different trees" | Operators debug the raw file and miss the read the JVM actually uses |

The pain is not that seniors misunderstand databases. They understand them too well. They do not trust a child folder to show a parent key without also writing that key into the child.

## The Aha

**Parent links are operational.** The server flattens the chain into the tree your process already holds. `get` does not change. You do not walk `factory`, then `stage`, then `qa` inside the request. You read `checkout/db/host` and the value is already `stage.db`.

The child file stays small. Inherited rows are visible in the dashboard and locked. They are not saved on the child. **Override** writes a copy of that one value onto the open profile and leaves the parent alone.

## What Kiponos does with a parent

[Kiponos.io](https://kiponos.io) is the live config hub for this checkout service. The process connects once. A WebSocket delta merges into an in-memory tree. The hot path calls `get` on that tree and does not touch the network.

The profile path is still four names: app, release, environment, profile. For this story the JVM points at `['checkout']['v1.0.0']['qa']['feature-x']`.

Two stored names build the chain, and they are not the same knob:

- `extendsEnv` sits on the **environment**. `qa` extends `stage`. `stage` extends `factory`. A profile that does not name its own parent follows that environment parent, and it follows the **same profile name**. `qa` / `base` therefore reads `stage` / `base`, which reads `factory` / `base`.
- `extendsProfile` sits on the **profile**. It wins on that profile node only. `qa` / `feature-x` extends profile `base`, so it reads `qa` / `base`. It does **not** also read `stage` / `feature-x`.

The SDK value is the flattened result. It does not carry an origin tag. Origin is a separate explain on the dashboard, so a log line stays a string. `GET /configs/` stays the raw overlay: the keys this profile actually stored, including the parent pointer, and not the inherited rows.

Java (Spring Boot 3 and Spring Boot 2), Python asyncio, and the React and Angular server peers all call `get` on that flattened tree. The browser does not hold the connect token, and it does not walk parents either.

## Architecture

![Architecture diagram](https://iili.io/oAte8F9.png)

1. Connect once — `Kiponos.createForCurrentTeam()` with the feature profile on the JVM.
2. The hub loads the flattened snapshot for that profile. The client does not merge parents.
3. A dashboard edit sends a delta for the key that changed. Inherited rows are not written back.
4. The SDK merges the delta on a WebSocket thread.
5. The next request reads local memory.

## The tree the feature profile actually reads

Raw values, before the flatten. Only the listed key changes on each child. Everything else stays on the older profile.

```yaml
# factory / base
checkout:
  db:
    host: factory.db
    port: "5432"
    name: orders
    ssl: "true"
  log:
    level: info
    sample: "0.2"
  http:
    timeout_ms: "2500"
    retries: "2"
  flags:
    shadow_traffic: "off"

# stage / base  — environment extends factory
#   checkout.db.host: stage.db

# qa / base  — environment extends stage
#   checkout.log.level: debug

# qa / feature-x  — profile extends base
#   checkout.db.port: "5433"
```

Four folders, nine keys. On `qa` / `feature-x` the process reads:

| Key | Value | Why |
|-----|--------|-----|
| `checkout.db.host` | `stage.db` | stage overrode factory; nobody overrode stage |
| `checkout.db.port` | `5433` | feature-x stored its own port |
| `checkout.db.name` | `orders` | factory, untouched |
| `checkout.log.level` | `debug` | qa/base overrode factory; feature-x did not |
| `checkout.http.timeout_ms` | `2500` | factory, untouched |

`stage` / `feature-x` can exist and hold a different port. This profile does not read it, because the profile parent is `base` on `qa`, not a same-named profile on `stage`.

The dashboard shows the parent folders and keys with the same lock the team already uses for a frozen cell: bold, a lock icon, and the hover stripe. Opening a parent folder is allowed. Delete and rename are not. Those rows are not in the raw document. **Override** is the button that saves a copy on this profile. The parent keeps its own value. A later edit on stage does not move a child that has already taken a copy.

The folder pane draws the chain oldest first. For this profile the line is `factory / base → stage / base → qa / base → qa / feature-x`. Two controls sit on that line: the immediate parent environment (`stage`) and the open profile name (`feature-x`). The other names are text. Empty choices are `no parent` and, on a profile, `same name`.

## Integration — Spring Boot 3

Secrets stay in the environment. The host, the port, and the log level do not.

```java
@Configuration
public class KiponosConfig {

    @Bean(destroyMethod = "disconnect")
    public Kiponos kiponos() {
        return Kiponos.createForCurrentTeam();
    }
}
```

JVM profile, not a YAML copy:

```text
-Dkiponos="['checkout']['v1.0.0']['qa']['feature-x']"
```

The checkout service reads the flattened tree. It does not accept a parent path, and it does not merge maps.

```java
@Service
public class CheckoutDb {

    private final Kiponos kiponos;
    private final AtomicReference<FeatureCheckout> current = new AtomicReference<>();

    public CheckoutDb(Kiponos kiponos) {
        this.kiponos = kiponos;
        refresh();
        kiponos.afterValueChanged(change -> refresh());
    }

    private void refresh() {
        var db = kiponos.path("checkout", "db");
        var log = kiponos.path("checkout", "log");
        current.set(FeatureCheckout.of(
                db.get("host"),
                db.get("port"),
                log.get("level")));
    }

    public FeatureCheckout settings() {
        return current.get();
    }
}
```

`settings()` is the hot path. It returns the reference already in memory. Spring Boot 2 uses the same `get` against `sdk-boot-2`. A Python asyncio worker reads the same three keys from the same flattened profile. It also does not walk parents.

The runnable example that locks these three reads is [`examples/java/hierarchy-parent-env`](https://github.com/kiponos-io/kiponos-io/tree/master/examples/java/hierarchy-parent-env). `FeatureCheckout.of` trims the hub strings and falls back only when a value is blank. The test asserts the feature profile's triple: host `stage.db`, port `5433`, level `debug`.

## Real scenarios

| Moment | Without a parent chain | With Kiponos hierarchies |
|--------|------------------------|---------------------------|
| Staging moves the database host | Feature YAML still says `factory.db` | `qa/feature-x` reads `stage.db` on the next delta |
| The branch needs port 5433 | A sync script pastes staging's 5432 back | The port is the only key stored on the child |
| QA wants debug logs | A second copied file, then a redeploy | `qa/base` sets `level=debug`; the feature profile follows |
| Someone edits a parent cell from the child screen | The parent changes, or the child silently forks | The cell is locked. Override writes the child only |
| A same-named profile exists on stage | The feature branch accidentally reads it | `extendsProfile=base` reads `qa/base`, not `stage/feature-x` |

## Performance

- One WebSocket for the life of the process. The flatten happens before the snapshot and on each delta, not inside `authorize()`.
- `get` stays a local memory read. Adding a parent does not add a round trip to the checkout thread.
- The child document stays the raw overlay. Inherited keys are not written into it, so a save of the feature profile does not copy nine factory keys.
- `afterValueChanged` refreshes the `AtomicReference` when the hub sends a delta. The request thread never waits on that callback.
- A chain stops at the stored links. `feature-x` does not also open `stage/feature-x`, so the read set does not grow a surprise sibling.

## Compare to alternatives

| Approach | See the parent host | Keep a local port | Hot-path cost | Drift |
|----------|--------------------|-------------------|---------------|-------|
| Copied `application-feature-x.yml` | Only until staging moves | Until the next paste | None, until the next redeploy | Constant |
| Spring `spring.config.import` of a parent file | File-relative, restart to notice | Easy to overwrite | Restart | Parent file and child file diverge |
| `@RefreshScope` | Still your files | Still your files | Context refresh | Same copies, faster pain |
| Poll Redis for a merged map | If you wrote the merge | If you stored the override | Network on the poll | You own the merge bugs |
| **Kiponos parent chain** | **Flattened into `get`** | **Override stores one key** | **Memory read** | **Parent edits arrive as deltas** |

## When not to use parent environments

| Case | Do this instead |
|------|-----------------|
| Secrets, tokens, or a production password | The secret store. A parent chain is for operational values, not credentials |
| A schema change or a new required key the code cannot parse | A release. Hierarchies do not migrate types |
| Kubernetes replica count, ingress, or namespace layout | GitOps. The hub is the live tree inside a process that is already running |
| Two teams that must not see each other's values | Separate profiles with no parent link, not a clever override |
| A client-side merge "just in case the server forgot" | Do not. `get` is already flat. A second walker will disagree with the dashboard |

## Getting started

1. Open [kiponos.io](https://kiponos.io) and create app `checkout`, release `v1.0.0`.
2. On environment `factory`, profile `base`, store the nine keys in the YAML tree above. Leave the environment parent empty (`no parent`).
3. Create `stage` with parent environment `factory`. On `stage` / `base`, set `checkout.db.host` to `stage.db` only.
4. Create `qa` with parent environment `stage`. On `qa` / `base`, set `checkout.log.level` to `debug`.
5. Create profile `feature-x` under `qa`. Set its profile parent to `base` (not `same name`). Set `checkout.db.port` to `5433`.
6. Point the JVM at `-Dkiponos="['checkout']['v1.0.0']['qa']['feature-x']"` with `KIPONOS_ID` and `KIPONOS_ACCESS` from Connect.
7. Read `checkout/db/host`, `checkout/db/port`, and `checkout/log/level`. Expect `stage.db`, `5433`, and `debug`.
8. Change the stage host in the dashboard. The feature process should follow, until someone hits **Override** on that cell. After Override, the child keeps the copy and the parent keeps its own.

Fifteen minutes, one profile path, no pasted tree.

## Further reading

- [Developer Quickstart](https://github.com/kiponos-io/kiponos-io/blob/master/docs/devto-getting-started-developer-guide.md)
- [Product tour](https://dev.to/kiponos/getting-started-with-kiponosio-p5k)
- [GETTING-STARTED.md](https://github.com/kiponos-io/kiponos-io/blob/master/docs/GETTING-STARTED.md)
- [github.com/kiponos-io/kiponos-io](https://github.com/kiponos-io/kiponos-io)
- [Runnable example](https://github.com/kiponos-io/kiponos-io/tree/master/examples/java/hierarchy-parent-env)

---

*Kiponos.io — a feature profile stores the port it owns. The parent host stays on the parent.*
