package dev.surfacephp.plugins.socialauth;

import android.app.Activity;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.NoCredentialException;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import dev.surfacephp.app.SurfacePlugin;
import java.util.function.Consumer;
import org.json.JSONException;
import org.json.JSONObject;

public final class SocialAuth implements SurfacePlugin {
    private final Handler main = new Handler(Looper.getMainLooper());
    private Pending active;
    private boolean destroyed;

    private final class Pending implements CredentialManagerCallback<GetCredentialResponse, GetCredentialException> {
        final CancellationSignal signal = new CancellationSignal();
        final Runnable timeout = () -> cancel("timeout");
        Consumer<JSONObject> callback;

        Pending(Consumer<JSONObject> done) {
            callback = done;
            main.postDelayed(timeout, 240000);
        }

        void finish(String token, String error) {
            if (active != this) return;
            main.removeCallbacks(timeout);
            active = null;
            Consumer<JSONObject> done = callback;
            callback = null;
            done.accept(result(token, error));
        }

        void cancel(String error) {
            if (active != this) return;
            finish(null, error);
            try { signal.cancel(); } catch (RuntimeException ignored) {}
        }

        @Override public void onResult(GetCredentialResponse response) {
            if (active != this) return;
            String token = null;
            try {
                Credential credential = response.getCredential();
                if (GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
                    token = GoogleIdTokenCredential.createFrom(credential.getData()).getIdToken();
                }
            } catch (Exception | LinkageError invalid) { /* Never include credential contents in an error. */ }
            if (token == null || !token.matches("[!-~]{1,65536}")) finish(null, "invalid_credential");
            else finish(token, null);
        }

        @Override public void onError(GetCredentialException error) {
            finish(null, error instanceof GetCredentialCancellationException ? "cancelled"
                    : error instanceof NoCredentialException ? "no_credential" : "sign_in_failed");
        }
    }

    private static JSONObject result(String token, String error) {
        try {
            if (error != null) return new JSONObject().put("ok", false).put("error", error);
            JSONObject value = new JSONObject().put("provider", "google").put("idToken", token);
            return new JSONObject().put("ok", true).put("value", value);
        } catch (JSONException impossible) {
            throw new AssertionError(impossible);
        }
    }

    @Override public void onHostDestroyed() {
        destroyed = true;
        if (active != null) active.cancel("cancelled");
    }

    @Override public void call(Activity host, String op, JSONObject args, Consumer<JSONObject> done) {
        if (destroyed) { done.accept(result(null, "cancelled")); return; }
        if (!"google".equals(op)) { done.accept(result(null, "unsupported_provider")); return; }
        if (active != null) { done.accept(result(null, "busy")); return; }
        String nonce = args.optString("nonce");
        String client = args.optString("clientId");
        if (!(args.opt("nonce") instanceof String) || !(args.opt("clientId") instanceof String)
                || !nonce.matches("[A-Za-z0-9_-]{22,256}") ||
                !client.matches("[0-9]+-[A-Za-z0-9_-]+\\.apps\\.googleusercontent\\.com")) {
            done.accept(result(null, "invalid_request"));
            return;
        }
        Pending pending = new Pending(done);
        active = pending;
        try {
            GetSignInWithGoogleOption option = new GetSignInWithGoogleOption.Builder(client)
                    .setNonce(nonce).build();
            GetCredentialRequest request = new GetCredentialRequest.Builder()
                    .addCredentialOption(option).build();
            CredentialManager.create(host).getCredentialAsync(host, request, pending.signal, host.getMainExecutor(), pending);
        } catch (RuntimeException | LinkageError error) {
            pending.finish(null, "sign_in_failed");
        }
    }
}
