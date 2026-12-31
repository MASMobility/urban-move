# identity

Sign-up, login with mandatory MFA, sessions and roles. It is a thin layer over Amazon Cognito and stores nothing
([ADR-0004](../../../documents/adr/0004-cognito-for-authentication.md)). Its routes are in the
[backend README](../../README.md) and in `documents/contracts/api.json`.

## Logging in

```text
register ─► confirm with the emailed code ─► login ─► MFA_SETUP ─► mfa/setup ─► mfa/setup/verify ─► tokens
                                               └────► SOFTWARE_TOKEN_MFA ─► login/mfa ───────────► tokens
```

The first login of an account asks for `MFA_SETUP`; the next ones, for a code. `login` alone never returns tokens.

## What is not obvious

- **Cognito confirms the account before it calls `identity-on-confirmation`.** If that Lambda fails, the account exists but has
  no role and `UserRegistered` is not published. An admin gives it a role with `PUT /identity/users/{userId}/role`.
- **A role replaces the previous one**, so a person has a single role. The tokens already issued keep the old one until they
  expire (15 minutes).
- **The first admin** is added to the group `admin` by hand in Cognito, because only an admin can give roles.
- **Unknown email and wrong password give the same answer**, so nobody can find out who has an account by logging in.
  `register` does say that an email is taken, as `api.json` asks.
- **Too many attempts give 429**, decided by Cognito.
- **Registering, confirming and starting the MFA need no IAM permission**: their `uses` is the `app-client`, not the
  `user-pool`, so a public route can never change a role.
- **Handlers call a port directly when Cognito does all the work.** `application/` only has what takes more than one step:
  `RoleAssigner`, `RegistrationCompleter` and `AccountCloser`.
