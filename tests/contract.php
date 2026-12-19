<?php

declare(strict_types=1);

use Surface\SocialAuth\SocialAuth;
use Surface\NativePluginException;

require ($argv[1] ?? dirname(__DIR__) . '/vendor/autoload.php');
require_once dirname(__DIR__) . '/src/SocialAuth.php';

function surface_native_call(string $plugin, string $op, string $payload): string
{
    global $calls, $cancel;
    $calls[] = [$plugin, $op, json_decode($payload, true, flags: JSON_THROW_ON_ERROR)];
    if ($cancel) {
        return '{"ok":false,"error":"cancelled"}';
    }
    return json_encode(['ok' => true, 'value' => ['provider' => $op, 'idToken' => 'fixture']]);
}

$client = '12345-web.apps.googleusercontent.com';
$nonce = str_repeat('a', 43);
$calls = [];
$cancel = false;
foreach ([
    fn() => SocialAuth::google('invalid', $nonce),
    fn() => SocialAuth::apple('short'),
    fn() => SocialAuth::google($client, $nonce . "\n"),
    fn() => SocialAuth::apple(str_repeat('x', 257)),
] as $invalid) {
    try {
        $invalid();
        throw new LogicException('Invalid input accepted');
    } catch (InvalidArgumentException) {
    }
}
$values = [];
foreach ([SocialAuth::google($client, $nonce), SocialAuth::apple($nonce)] as $request) {
    $request->then(function ($value) use (&$values) {
        $values[] = $value;
    });
}
Surface\NativeRequest::tick();
if ($calls !== [
    ['social_auth', 'google', ['nonce' => $nonce, 'clientId' => $client]],
    ['social_auth', 'apple', ['nonce' => $nonce]],
] || $values !== [
    ['provider' => 'google', 'idToken' => 'fixture'],
    ['provider' => 'apple', 'idToken' => 'fixture'],
]) {
    throw new LogicException('Unexpected native dispatch or response');
}
$cancel = true;
try {
    SocialAuth::apple($nonce);
    throw new LogicException('Cancellation ignored');
} catch (NativePluginException $error) {
    if (!str_contains($error->getMessage(), 'cancelled')) {
        throw $error;
    }
}
echo "Social Auth contract passed\n";
