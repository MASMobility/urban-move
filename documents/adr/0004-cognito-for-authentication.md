# ADR-0004: Amazon Cognito instead of our own authentication

- **Status:** Accepted
- **Date:** 2026-12-08
- **Last changed:** 2027-01-01
- **Related:** [ADR-0003](0003-stateless-services-and-race-guards.md)

Amazon Cognito user pools handle sign-up, login with mandatory MFA, sessions and roles, and hold users' personal data and push endpoints. Identity and Profiles are thin, stateless Lambdas over Cognito. A restricted copy of profile data in the lake serves analytics.

## Context and problem

UrbanMove needs registration with email confirmation, login with mandatory TOTP MFA, token refresh, logout, and roles that separate end users, maintenance staff and administration. Each of these is security-critical. ADR-0003 also requires that no service keeps a table unless it must refuse a competing action, and profile data is still needed for aggregations in the data lake.

## Decision drivers

- Security: password storage, MFA, brute-force protection and signing-key rotation must be done correctly.
- Effort: none of this is UrbanMove's business logic.
- Statelessness: no credentials or profiles table owned by a service (ADR-0003).
- Privacy: personal data must be removable, and readable only by those who need it.
- Integration: tokens are checked at API Gateway, without code in each service.

## Considered options

1. **Our own authentication service.** A users table, password hashing (bcrypt or Argon2), JWT signing with rotated keys, TOTP MFA, lockouts and password-reset emails. Rejected: security-critical code to write and maintain, plus a credentials table and signing keys to protect.
2. **Self-hosted Keycloak.** Rejected: a stateful server and its database to run and patch, against ADR-0003.
3. **An external provider such as Auth0.** Rejected: outside AWS, costs more beyond its free tier, and offers nothing Cognito lacks here.
4. **Amazon Cognito user pools.** Chosen.

## Decision outcome

Chosen option: 4.

- **Accounts and MFA:** one user pool with email sign-up and TOTP MFA required for every account. The Identity Lambdas wrap the Cognito calls behind the `/identity` endpoints.
- **Roles:** the Cognito groups `users` (end users), `staff` (maintenance and field crews) and `admin`, one per account. The access token lists them in `cognito:groups`, and the code shared by the services (`HttpAccess`) checks them.
- **Who gets each role:** a confirmed account is `users`, or `admin` if its email is the `admin_email` of the deployment. An admin can make a user `staff` or take it away; the API never creates or changes an admin.
- **Tokens:** the API Gateway JWT authorizer validates signature, issuer, audience and expiry on every request. Access tokens last 15 minutes and a session 30 days.
- **Profile data:** name, email, phone, preferred language and notification preference are Cognito user attributes. Profiles reads and writes them there, so they are always current.
- **Who changes that data:** only our Lambdas. A Cognito token also works directly against Cognito, without going through our API, so the pool has two app clients: one that only creates accounts and never gives tokens, and one that logs people in and cannot write any attribute that UrbanMove uses.
- **No direct use of Cognito:** a token also carries the scope `aws.cognito.signin.user.admin`, which lets its owner call Cognito without our API. The trigger `identity-on-token` removes it from every token before Cognito issues it, and passes the groups on, because without them Cognito would leave the token without roles. This needs version 2 of the event, so the user pool has the Essentials plan.
- **Password and deletion of an account:** they go through our API too. `PUT /identity/password` asks for the current password and closes every session; an account is deleted with `DELETE /profiles/me`, which keeps the rest of the system informed with ProfileDeactivated.
- **Names of our own:** the API says `MFA_CODE` and `MFA_SETUP`, not the names of the Cognito challenges. Only the classes of `adapters/out` and the two Cognito triggers know them.
- **Push notifications:** the SNS endpoint for a user's device is stored as a Cognito attribute. Device tokens never go to events or the lake.
- **Events:** UserRegistered, ProfileUpdated and ProfileDeactivated carry the userId and, for updates, only the names of the changed fields.
- **Analytics:** a snapshot builder rewrites a `curated/profiles` table in the lake from Cognito. It lives under its own S3 prefix, encrypted with its own KMS key; analysts join on userId and only the few queries that need a name or email may read it. Deleting a user means rewriting that one table, because no personal data sits in the append-only `raw/` zone.
- **Logical deletion:** ProfileDeactivated makes Identity disable the user and sign them out of every device.

## Consequences

- Good: UrbanMove writes no password, MFA or token-signing code, and stores no credentials.
- Good: Identity, Profiles and Notifications are stateless (ADR-0003).
- Good: an erasure request touches Cognito and one curated table, not years of raw files.
- Bad: dependence on AWS. Password hashes cannot be exported, so leaving Cognito means a migration trigger or a password reset for every user.
- Good: another provider means new classes in `adapters/out`, new Terraform and another token authorizer. The routes, the use cases and the client apps stay the same.
- Bad: every login and every refresh also needs the Lambda `identity-on-token`, which has 5 seconds to answer.
- Bad: the operations of Cognito that need no token, such as asking for a code to reset a password, still answer directly to whoever knows the id of the app client.
- Bad: an access token already issued stays valid until it expires, which is why its lifetime is short.
- Bad: Cognito's admin APIs have request quotas, so they suit per-event lookups at this project's scale but not a check on every API request.
- Bad: custom attributes cannot be renamed or removed once created, so they must be chosen carefully.

## Confirmation

- A request without a token, or with an expired one, gets 401 from API Gateway, with no service invoked.
- A login without an MFA code never returns tokens.
- No event schema contains an email, name, phone or device-token field (enforced by `additionalProperties: false`).
- With their own token, nobody can change their email, name or phone directly in Cognito (`IdentityFlowIT`).
- On AWS, `ChangePassword` and `DeleteUser` called directly with the token of a user are rejected. Pending: the emulator does not run the trigger, and the AWS documentation does not name these two operations.
- An admin gets 403 when trying to create another admin or to change the role of one.