# hierarchy-parent-env

A feature profile reads the parent tree. It stores only the port it owns.

The server flattens the chain. `get` does not walk parents and does not write inherited keys into the child.

## Chain

| Profile | Link | What it stores |
|---------|------|----------------|
| `factory` / `base` | no parent | host `factory.db`, port `5432`, level `info` |
| `stage` / `base` | environment extends `factory` | host `stage.db` |
| `qa` / `base` | environment extends `stage` | level `debug` |
| `qa` / `feature-x` | profile extends `base` | port `5433` |

`qa` / `feature-x` reads host `stage.db`, port `5433`, level `debug`. It does not also read `stage` / `feature-x`.

JVM profile:

```text
['checkout']['v1.0.0']['qa']['feature-x']
```

## Run

```bash
cd examples/java/hierarchy-parent-env
cp kiponos.local.env.example kiponos.local.env   # from kiponos.io → Connect
./gradlew test
./gradlew run
```

`test` locks the flattened triple and the blank fallbacks. `run` prints the connected profile. It does not write host, port, level, or a parent link.

## Peers

| Peer | Role |
|------|------|
| Java | this example — `createForCurrentTeam()` |
| Python | asyncio `get` on the same flattened keys |
| React | `@kiponos/react` server peer — never browser tokens |
| Angular | `@kiponos/angular` server peer — same moral |

Medium draft: `docs/examples/medium-drafts/hierarchy-parent-env.md`  
dev.to essay: `docs/devto-aha-hierarchy-flatten.md`
