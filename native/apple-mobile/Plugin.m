#import "SurfaceApplePlugin.h"
#if TARGET_OS_IOS
#define SurfacePendingOperation SurfaceSignInOperation
#define SurfaceAuthorizationSession SurfaceSignInSession
#include "../apple-operation.h"
#include "../apple-authorization.h"
#endif

SURFACE_APPLE_PLUGIN(social_auth, ^(NSString *op, NSDictionary *args, SurfaceCompletion done) {
#if TARGET_OS_IOS
    if (![op isEqualToString:@"apple"]) { done(nil, @"unsupported_provider"); return; }
    if (authorization) { done(nil, @"busy"); return; }
    NSString *nonce = args[@"nonce"];
    if (!surfaceMatches(nonce, @"\\A[A-Za-z0-9_-]{22,256}\\z")) { done(nil, @"invalid_request"); return; }
    @try {
        ASAuthorizationAppleIDRequest *request = [[ASAuthorizationAppleIDProvider new] createRequest];
        request.nonce = nonce;
        surfaceAuthorize(request, @"sign_in_failed", done, ^NSDictionary *(id credential) {
            if (![credential isKindOfClass:ASAuthorizationAppleIDCredential.class]) return nil;
            NSData *data = [credential identityToken];
            if (![data isKindOfClass:NSData.class] || !data.length || data.length > 65536) return nil;
            NSString *token = [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding];
            if (!surfaceMatches(token, @"\\A[a-zA-Z0-9_-]+\\.[a-zA-Z0-9_-]+\\.[a-zA-Z0-9_-]+\\z")) return nil;
            return @{@"provider":@"apple", @"idToken":token};
        });
    } @catch (NSException *exception) {
        done(nil, @"sign_in_failed");
    }
#else
    done(nil, @"unsupported_provider");
#endif
})
