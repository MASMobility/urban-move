# frontend — the client applications

Astro + Tailwind CSS. They are the **three differentiated interfaces** the statement asks for, with separated
responsibilities: each one talks to the API with the role that corresponds to it.

For now `applications/frontend/` only contains this README: the application is still to be created (see "Pending").

## The three applications

| Application | Who uses it (role) | What for |
| --- | --- | --- |
| Users | `users` | register, see available resources by zone, reserve, start and finish rides, check their history |
| Maintenance and operations | `staff`, `admin` | see resources with low battery or breakdown, withdraw and reinstate them, record tasks and purchases, manage relocation orders |
| Operational dashboard | `staff`, `admin` | fleet state, reservations and rides per time slot, zones with deficit or excess, orders and system health |

## Which routes each one uses

The complete route table, with method, role and status, is in `applications/backend/README.md` (generated from
`applications/backend/functions.json`). Here only the split, by prefix:

| Application | Route prefixes |
| --- | --- |
| Users (`users`) | `/identity/*`, `/profiles/me`, `/zones`, `/availability/*`, `/telemetry/vehicles/{vehicleId}/battery`, `/reservations/*`, `/rides/*`, `/incidents` (create), `/history/rides`, `/history/reservations`, `/notifications/devices`, `/notifications/subscriptions` |
| Maintenance and operations (`staff`) | `/inventory/*`, `/availability/fleet/*`, `/telemetry/vehicles/*`, `/incidents`, `/maintenance/*`, `/relocation/*`, `/history/vehicles/{vehicleId}`, `/history/maintenance/*`, `/history/relocation/*`, `/history/incidents/*` |
| Operational dashboard (`staff`, `admin`) | `/analytics/*` (`/analytics/system-health` is `admin` only), plus `/acquisitions`, `/zones/{zoneId}` edits and `/notifications` for `admin` |

The full contract, with the roles of each operation (`x-roles`), is `documents/contracts/api.json`. The dashboard
paints its first screen from `GET /analytics/kpis` and asks for the detail of each chart only when needed.

Authentication is Amazon Cognito with mandatory TOTP MFA (ADR-0004): the app signs in through the `/identity/*`
routes and sends the Cognito access token in the `Authorization` header; the API Gateway JWT authorizer validates
it. The frontend never computes business logic: neither costs nor availability.

## Mobile performance

It is measured with Lighthouse in mobile mode and cared for by design: Astro sends no JavaScript except in
islands, and these are hydrated only when visible. The concrete budget for JavaScript, images and fonts is still
to be set.

## Pending

- **Create the project:** decide whether it is three Astro applications or one with three role-protected areas,
  and document how to run, build and test it (real commands from `package.json`).
- **API client:** a single interface with a test implementation (simulated data) and one against the real
  backend, chosen by an environment variable.
- **Mobile performance budget** and the latest measurement.
- **Deployment:** what is published and where (see `applications/infra-core/README.md`).
