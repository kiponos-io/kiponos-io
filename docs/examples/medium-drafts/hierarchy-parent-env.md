# We Pasted Staging Into the Feature Branch and Lost the Only Port That Mattered

*A traveler's note from a QA weekend: the feature profile that should have seen the parent, and should have stored nothing else.*

---

I have watched this paste happen in three release trains. Once in a war room. Once on a redeploy bridge while the on-call lead still had a pager in their hand. Once in an airport hotel where the only quiet room was next to the ice machine.

The sentence is always the same. "Just copy staging into the feature branch so QA can see the database."

It sounds careful. It is how the only local decision dies.

---

## What went wrong

The branch owned one number. Port `5433`. Staging owned the host, `stage.db`. Factory still had the old host, `factory.db`, and the old port, `5432`. QA wanted debug logs on the shared base profile, not on every feature branch.

The paste put all of staging into the feature file. Then someone "refreshed" the paste a week later. Port `5433` became `5432` again. Checkout tests quietly opened the factory database, because the host in the copied file had been stale since the quarter before.

I have sat through the postmortem. Nobody had changed Java. The jar was innocent. The tree was a photocopy.

The on-call fix was another photocopy, plus a redeploy, plus a promise to remember which keys were "really local." Promises do not survive the next paste.

---

## What the child should see

The feature profile should read as if the parents were its own tree, and it should write almost nothing.

The chain we actually wanted, oldest first:

1. `factory` / `base` — host `factory.db`, port `5432`, log level `info`
2. `stage` / `base` extends that environment — host becomes `stage.db`
3. `qa` / `base` extends stage — log level becomes `debug`
4. `qa` / `feature-x` extends profile `base` — port becomes `5433`

Open `qa` / `feature-x`. The read is host `stage.db`, port `5433`, level `debug`.

`feature-x` does not also open `stage` / `feature-x`. A profile parent wins on that profile only. When a profile does not name a parent, the same profile name follows the parent environment. That is why `qa` / `base` reads `stage` / `base`, and why a feature profile that names `base` does not follow a feature profile on stage.

The server flattens that chain. The SDK `get` is unchanged. The value has no origin sticker on it. The dashboard can explain where a cell came from. The request log should stay a string.

`GET /configs/` remains the raw overlay. On the feature profile that document stores the port and the parent pointer. It does not store a copy of the factory tree. Inherited rows show up in the dashboard already locked. They are not saved on the child until someone chooses **Override**, which writes that one value onto the open profile and leaves the parent alone.

The read chain is the whole parent walk. The feature profile does not open a same-named profile on stage.

<!-- medium-img: diagram-read-chain.png -->

---

## The lock is the old lock

I did not want a new coat of paint for "this came from a parent." The dashboard already knew how to lock a cell: the hover stripe, the lock icon, the folder that can be opened and cannot be renamed.

Parent folders and parent keys use that same lock. They sit in the same folder chips and the same item table as local rows. They are not indented into a side closet. You can look inside a parent folder. You cannot delete it from the child, and you cannot unlock it into a write against the parent.

Override is the honest fork. The title on that action is the product: save this value on this profile. The parent keeps its own. After that, a host change on stage no longer moves the child. Until that click, the child follows.

The folder pane shows the chain oldest first, as a line of names, not as a second product. For this story the line reads factory, then stage, then qa base, then the feature profile. The buttons are the immediate parent environment and the open profile name. Clearing a parent is `no parent`. Leaving a profile on the same name as its environment parent is `same name`.

Override copies one value onto the open profile and the parent keeps its own.

<!-- medium-img: diagram-override.png -->

---

## The example

The runnable tree is [`examples/java/hierarchy-parent-env`](https://github.com/kiponos-io/kiponos-io/tree/master/examples/java/hierarchy-parent-env).

The app does not merge parents. It reads three strings the hub has already flattened. Blank falls back. A real value does not.

```java
public static FeatureCheckout of(String host, String port, String logLevel) {
    return new FeatureCheckout(
            blank(host) ? "localhost" : host.trim(),
            parsePort(port),
            blank(logLevel) ? "info" : logLevel.trim());
}
```

Point the JVM at the feature profile after the dashboard chain exists:

```text
-Dkiponos="['checkout']['v1.0.0']['qa']['feature-x']"
```

`CheckoutDb` in the essay's Spring wiring calls `kiponos.path("checkout", "db").get("host")` and the same for port and log level, then keeps an `AtomicReference` for the request thread. `afterValueChanged` refreshes that reference. The hot path never walks `factory`.

Python asyncio uses the same flattened `get`. The React and Angular peers belong on the server. The browser does not hold the connect token and does not grow its own parent walker.

---

## How to try

```bash
cd examples/java/hierarchy-parent-env
cp kiponos.local.env.example kiponos.local.env
# KIPONOS_ID and KIPONOS_ACCESS from kiponos.io → Connect
./gradlew test
```

`./gradlew test` does not need a live hub. It locks the feature triple: `stage.db`, `5433`, `debug`. It also locks the rule that a blank port becomes `5432` and a blank level becomes `info`, so a missing hub value cannot look like a successful override.

`./gradlew run` prints whatever the connected profile already flattened. It does not write host, port, or level, and it does not set a parent link. If you have not built the chain, the defaults are a hint to open the dashboard, not a second source of truth.

---

## The moral

People should not have to ship a release, or paste a parent folder, to keep a feature branch on the staging host.

Store the port the branch owns. Let the parent environments supply the rest. Look at the locked cells when you need to see where a value came from. Hit Override only when the child must stop following. Leave the parent alone.

That is the whole release. The rest is `get`.

---

## What I would not use it for

| Leave it out | Why |
|--------------|-----|
| Passwords and access tokens | A parent chain is operational state, not a secret store |
| A new field the running jar cannot parse | That is a release, not a parent link |
| Replica count and ingress | GitOps still owns the cluster |
| A merge function inside the service "to be safe" | The server already flattened. A second merge will lie |

---

*The feature branch keeps port 5433. Staging keeps the host. Nobody pastes the tree again.*
