package dev.surfacephp.plugins.socialauth;

import android.app.Activity;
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
    private boolean active;

    private static JSONObject result(String token, String error) {
        try {
            if (error != null) return new JSONObject().put("ok", false).put("error", error);
            JSONObject value = new JSONObject().put("provider", "google").put("idToken", token);
            return new JSONObject().put("ok", true).put("value", value);
        } catch (JSONException impossible) {
            throw new AssertionError(impossible);
        }
    }

    @Override public void call(Activity host, String op, JSONObject args, Consumer<JSONObject> done) {
        if (!"google".equals(op)) { done.accept(result(null, "unsupported_provider")); return; }
        if (active) { done.accept(result(null, "busy")); return; }
        String nonce = args.optString("nonce");
        String client = args.optString("clientId");
        if (!nonce.matches("[A-Za-z0-9_-]{22,256}") ||
                !client.matches("[0-9]+-[A-Za-z0-9_-]+\\.apps\\.googleusercontent\\.com")) {
            done.accept(result(null, "invalid_request"));
            return;
        }
        active = true;
        try {
            GetSignInWithGoogleOption option = new GetSignInWithGoogleOption.Builder(client)
                    .setNonce(nonce).build();
            GetCredentialRequest request = new GetCredentialRequest.Builder()
                    .addCredentialOption(option).build();
            CredentialManager.create(host).getCredentialAsync(host, request, null, host.getMainExecutor(),
                    new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                @Override public void onResult(GetCredentialResponse response) {
                    active = false;
                    Credential credential = response.getCredential();
                    String token = null;
                    if (GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
                        try {
                            token = GoogleIdTokenCredential.createFrom(credential.getData()).getIdToken();
                        } catch (Exception invalid) {
                            // Never attach credential contents to errors.
                        }
                    }
                    done.accept(result(token, token == null || token.isEmpty() ? "invalid_credential" : null));
                }
                @Override public void onError(GetCredentialException error) {
                    active = false;
                    done.accept(result(null, error instanceof GetCredentialCancellationException ? "cancelled"
                            : error instanceof NoCredentialException ? "no_credential" : "sign_in_failed"));
                }
            });
        } catch (RuntimeException error) {
            active = false;
            done.accept(result(null, "sign_in_failed"));
        }
    }
}
