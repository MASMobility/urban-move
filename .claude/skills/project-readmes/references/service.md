# applications/<service>/README.md and applications/data-platform/README.md

Title: `# <service>`. Opening: what the service does in one or two sentences, whether it owns a table and why
(ADR-0003), and a link to the generated tables of `applications/README.md` for its routes, events and permissions (do not
copy them).

Sections for a microservice:

1. **Use cases**: the application layer, one line each, and the port each one uses.
2. **Table** (only the three stateful services): `Key | What the item holds`, indexes (GSI) and TTL.
3. **Each pattern, its operation**: table `# | Method | Operation (GetItem/Query/TransactWrite...) | Note`.
   Point out where conditions guarantee uniqueness or idempotency (for example the reservation per vehicle).
4. **Decisions that matter**: each with the problem and why this solution and not the alternative (why a GSI, why a
   lock item, why conditions instead of `if`).
5. **Pending**.

Sections for `data-platform`:

1. **Data lake**: zones `raw/`, `trusted/`, `curated/`, who writes each, partition scheme, how an event gets there.
2. **Data marts**: table `Mart | Kind | Technology | Built by | Read by`, an example query or indicator for each, and
   which one feeds the relocation decision.
3. **Initial load**: how data is seeded and reset (real commands).
4. **Pending**.

Source: the service's entries in `applications/functions.json` (`uses`, `publishes`, `consumes`), its `adapters/out/`
code, ADRs in `documents/adr/`.
