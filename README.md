<p align="center">
  <a href="https://github.com/SurfacePHP/surface"><img src="docs/banner.svg" alt="SurfacePHP Social Auth" width="100%"></a>
</p>

<p align="center"><strong>Google sign-in on Android and Sign in with Apple on iOS for SurfacePHP</strong></p>

<p align="center"><a href="LICENSE">MIT</a> · <a href="https://opencollective.com/surfacephp">Sponsor SurfacePHP</a></p>

This plugin requests a provider ID token. Your backend authenticates
the user. Requires a custom mobile build with SurfacePHP 0.5.0+.

Install in your app with the private catalog configured and rebuild:

```sh
surface plugin add social-auth
```

* **Android:** register your package and signing certificate with Google.
  Create a web OAuth client in the same project. Use its public client ID
  for the button below. The builder downloads AndroidX Credential Manager
  and Google ID through Gradle.
* **iOS:** enable Sign in with Apple on the bundle identifier and regenerate
  the profile. Include `com.apple.developer.applesignin` with array value
  `["Default"]` in the signing entitlements (`APPLE_ENTITLEMENTS`).

On a provider button tap, request a fresh single-use nonce from your server
(32 random bytes encoded as unpadded base64url), tied to the current login.
Pass the nonce unchanged. Choose one call for the current platform:

```php
use Surface\SocialAuth\SocialAuth;

$request = SocialAuth::google($webClientId, $nonce); // Android
// $request = SocialAuth::apple($nonce);            // iOS
$request->then($sendToBackend, $handleFailure);
```

Handle synchronous exceptions as well as asynchronous failures. A successful
callback receives `['provider' => 'google' or 'apple', 'idToken' => string]`.
Cancellation reports `cancelled`; overlapping requests report `busy`.
No email or profile scopes are requested.

Rebuild the Android app after upgrading. The sign-in request also reports
`no_credential`, `sign_in_failed`, `invalid_credential` and a four-minute
`timeout`. Host destruction cancels the request and discards late replies.
The Apple operation reports `unsupported_provider` on Android. Obtain a
new nonce before retrying. Public PHP method signatures are unchanged.

Rebuild iOS clients to apply the same four-minute deadline. The Apple
request requires a foreground window (`no_presenter`); termination returns
`host_closed`. A missing or malformed identity token returns `invalid_credential`.

Send the token over HTTPS. Use the provider's supported verifier on the server
to check signature, issuer, audience (web client ID or Apple bundle ID),
expiry and the exact nonce. Consume the challenge atomically, then identify
the account by issuer and subject. Never log tokens, embed client secrets or
grant a session from an unverified client response.

Run `php tests/contract.php /path/to/surface/autoload.php` with CLI PHP.
This exercises the PHP contract with a fake host. Device testing requires
configured Google and Apple accounts and signing credentials.


## Desktop support

Desktop uses the system browser and your existing trusted HTTPS backend.
Set `SURFACE_SOCIAL_AUTH_ORIGIN=https://your.example.org` for `surface run`
and `surface build`. An explicit port is allowed. A prebuilt plugin reads the
origin packaged by the SDK. A custom Cargo build can still pin the origin;
a conflicting app setting fails. For an internal CA, optionally set
`SURFACE_SOCIAL_AUTH_CA_FILE` to an absolute path to one public CA certificate
in PEM format at build time. The browser needs its own trusted connection.
Sign the application and protect the plugin directory. A backend implementing
the following endpoints is required; keep all provider secrets on the server.

* POST `/surface/social-auth/start` receives JSON `{operation,arguments}` from the PHP call. Validate the operation and bind it to an existing user-initiated server session. Respond with two distinct random 32-byte base64url strings `{launch,poll}` (five-minute TTL).
* GET `/surface/social-auth/open/{launch}` exchanges the single-use code for the browser session. Strip it by redirecting immediately; use no-store, no-referrer, HTTPS, and redact sensitive paths and bodies from logs. Show the user what they are approving.
* POST `/surface/social-auth/status` with bearer `poll` returns `{state}`: pending, cancelled, failed or completed. Consume completed results once. Never accept a browser redirect as proof of success. The client waits up to five minutes and reports `status_unknown` on lost responses.

Implement the corresponding Google or Apple authorization code flow server-side with state, nonce, PKCE where supported, and exact redirect matching. Bind the browser session to the requesting device with a user-visible confirmation. Return `provider` and `idToken` alongside completed. Validate the ID token on your server before creating an authenticated session.
