<?php

declare(strict_types=1);

namespace Surface\SocialAuth;

use InvalidArgumentException;
use Surface\Native;
use Surface\NativeRequest;

final class SocialAuth
{
    /** Call from a Google sign-in button. Use the backend's web OAuth client ID. */
    public static function google(string $clientId, string $nonce): NativeRequest
    {
        if (!preg_match('/\A[0-9]+-[a-zA-Z0-9_-]+\.apps\.googleusercontent\.com\z/', $clientId)) {
            throw new InvalidArgumentException('Expected a Google web client ID.');
        }
        return self::start('google', $nonce, ['clientId' => $clientId]);
    }

    public static function apple(string $nonce): NativeRequest
    {
        return self::start('apple', $nonce, []);
    }

    private static function start(string $provider, string $nonce, array $options): NativeRequest
    {
        if (!preg_match('/\A[A-Za-z0-9_-]{22,256}\z/', $nonce)) {
            throw new InvalidArgumentException('Expected an unpadded base64url nonce (22–256 characters).');
        }
        return Native::request('social_auth', $provider, ['nonce' => $nonce] + $options);
    }
}
