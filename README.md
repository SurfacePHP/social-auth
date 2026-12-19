# SurfacePHP Social Auth

This development package requests a provider ID token. Your backend authenticates
the user. Requires a custom mobile build with SurfacePHP 0.5.0+.

For local installation, register this checkout as a Composer path repository
in your app, then rebuild:

```sh
composer config repositories.social-auth path /absolute/path/to/social-auth
composer require surfacephp/social-auth:dev-main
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

Send the token over HTTPS. Use the provider's supported verifier on the server
to check signature, issuer, audience (web client ID or Apple bundle ID),
expiry and the exact nonce. Consume the challenge atomically, then identify
the account by issuer and subject. Never log tokens, embed client secrets or
grant a session from an unverified client response.

Run `php tests/contract.php /path/to/surface/autoload.php` with CLI PHP.
This exercises the PHP contract with a fake host. Device testing requires
configured Google and Apple accounts and signing credentials.
