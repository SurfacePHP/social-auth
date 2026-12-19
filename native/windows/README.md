Desktop uses the system browser and your existing trusted HTTPS backend. Compile with `SURFACE_SOCIAL_AUTH_ORIGIN=https://your.example.org` and install this build only in your own app. A backend implementing the following endpoints is required; no provider secret belongs in the client.

* POST `/surface/social-auth/start` receives JSON `{operation,arguments}` from the PHP call. Validate the operation and bind it to an existing user-initiated server session. Respond with two distinct random 32-byte base64url strings `{launch,poll}` (five-minute TTL).
* GET `/surface/social-auth/open/{launch}` exchanges the single-use code for the browser session. Strip it by redirecting immediately; use no-store, no-referrer, HTTPS, and redact sensitive paths and bodies from logs. Show the user what they are approving.
* POST `/surface/social-auth/status` with bearer `poll` returns `{state}`: pending, cancelled, failed or completed. Consume completed results once. Never accept a browser redirect as proof of success. The client waits up to five minutes and reports `status_unknown` on lost responses.

Implement the corresponding Google or Apple authorization code flow server-side with state, nonce, PKCE where supported, and exact redirect matching. Bind the browser session to the requesting device with a user-visible confirmation. Return `provider` and `idToken` alongside completed. Validate the ID token on your server before creating an authenticated session.

Build with `cargo build --release --manifest-path native/windows/Cargo.toml`. Install the library in the SDK plugin cache for this target.
