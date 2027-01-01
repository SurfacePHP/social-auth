mod abi;
mod browser;
mod settings;
mod transport;

use browser::perform;
use serde_json::{json, Value};
use transport::{dispatch, Outcome};

const PLUGIN: &str = "social_auth";
const ENDPOINT: &str = "social-auth";
const DEFAULT_ORIGIN: Option<&str> = option_env!("SURFACE_SOCIAL_AUTH_ORIGIN");
const MISSING: &str = "build the app with SURFACE_SOCIAL_AUTH_ORIGIN";
const FAILURE: &str = "authorization_failed";

#[no_mangle]
pub extern "C" fn surface_plugin_shutdown() {
    transport::shutdown();
}

fn google_client(value: &str) -> bool {
    value
        .strip_suffix(".apps.googleusercontent.com")
        .and_then(|v| v.split_once('-'))
        .is_some_and(|(number, id)| {
            !number.is_empty()
                && number.bytes().all(|b| b.is_ascii_digit())
                && !id.is_empty()
                && id
                    .bytes()
                    .all(|b| b.is_ascii_alphanumeric() || b"_-".contains(&b))
        })
}

fn validate(op: &str, p: &Value) -> Outcome<()> {
    let nonce = p["nonce"].as_str().ok_or("nonce missing")?;
    if !matches!(op, "google" | "apple")
        || !(22..=256).contains(&nonce.len())
        || !nonce
            .bytes()
            .all(|b| b.is_ascii_alphanumeric() || b"_-".contains(&b))
        || op == "google" && !p["clientId"].as_str().is_some_and(google_client)
        || !p
            .as_object()
            .is_some_and(|m| m.len() == if op == "google" { 2 } else { 1 })
    {
        return Err("invalid authorization".into());
    }
    Ok(())
}

fn complete(op: &str, p: &Value) -> Outcome {
    let token = p["idToken"]
        .as_str()
        .filter(|s| {
            !s.is_empty()
                && s.len() <= 16384
                && !s.chars().any(|c| c.is_control() || c.is_whitespace())
        })
        .ok_or("missing token")?;
    if p["provider"] != op {
        return Err("wrong provider".into());
    }
    Ok(json!({"provider":op,"idToken":token}))
}

#[test]
fn provider() {
    assert!(complete("google", &json!({"provider":"apple","idToken":"test"})).is_err());
    assert!(complete("apple", &json!({"provider":"apple","idToken":"   "})).is_err());
    assert!(validate("apple", &json!({"nonce":"short"})).is_err());
    assert!(google_client("123-test.apps.googleusercontent.com"));
    assert!(!google_client("test.apps.googleusercontent.com"));
}
