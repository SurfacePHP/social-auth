#import "SurfaceApplePlugin.h"
#if TARGET_OS_IOS
#import <AuthenticationServices/AuthenticationServices.h>

@interface SurfaceSocialAuth : NSObject <ASAuthorizationControllerDelegate, ASAuthorizationControllerPresentationContextProviding>
@property(nonatomic, strong) ASAuthorizationController *controller;
@property(nonatomic, strong) UIWindow *window;
@property(nonatomic, copy) SurfaceCompletion completion;
@end

@implementation SurfaceSocialAuth
- (ASPresentationAnchor)presentationAnchorForAuthorizationController:(ASAuthorizationController *)controller {
    return self.window;
}
- (void)finish:(id)value error:(NSString *)error {
    SurfaceCompletion done = self.completion;
    self.completion = nil;
    self.controller = nil;
    self.window = nil;
    if (done) done(value, error);
}
- (void)authorizationController:(ASAuthorizationController *)controller didCompleteWithAuthorization:(ASAuthorization *)auth {
    if (controller != self.controller) return;
    if (![auth.credential isKindOfClass:ASAuthorizationAppleIDCredential.class]) {
        [self finish:nil error:@"invalid_credential"];
        return;
    }
    ASAuthorizationAppleIDCredential *credential = (id)auth.credential;
    NSData *data = credential.identityToken;
    NSString *token = data ? [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding] : nil;
    if (!token.length) { [self finish:nil error:@"invalid_credential"]; return; }
    [self finish:@{@"provider": @"apple", @"idToken": token} error:nil];
}
- (void)authorizationController:(ASAuthorizationController *)controller didCompleteWithError:(NSError *)error {
    if (controller != self.controller) return;
    BOOL cancelled = [error.domain isEqualToString:ASAuthorizationErrorDomain] && error.code == ASAuthorizationErrorCanceled;
    [self finish:nil error:(cancelled ? @"cancelled" : @"sign_in_failed")];
}
- (void)start:(NSString *)nonce done:(SurfaceCompletion)done {
    if (self.controller) { done(nil, @"busy"); return; }
    if (![nonce isKindOfClass:NSString.class] ||
        ![[NSPredicate predicateWithFormat:@"SELF MATCHES %@", @"[A-Za-z0-9_-]{22,256}"] evaluateWithObject:nonce]) {
        done(nil, @"invalid_request"); return;
    }
    self.window = surface_apple_presenter().view.window;
    if (!self.window) { done(nil, @"no_presenter"); return; }
    ASAuthorizationAppleIDRequest *request = [[ASAuthorizationAppleIDProvider new] createRequest];
    request.nonce = nonce;
    self.completion = done;
    self.controller = [[ASAuthorizationController alloc] initWithAuthorizationRequests:@[request]];
    self.controller.delegate = self;
    self.controller.presentationContextProvider = self;
    [self.controller performRequests];
}
@end
#endif

SURFACE_APPLE_PLUGIN(social_auth, ^(NSString *op, NSDictionary *args, SurfaceCompletion done) {
#if TARGET_OS_IOS
    if (![op isEqualToString:@"apple"]) { done(nil, @"unsupported_provider"); return; }
    static SurfaceSocialAuth *auth;
    if (!auth) auth = [SurfaceSocialAuth new];
    [auth start:args[@"nonce"] done:done];
#else
    done(nil, @"unsupported_provider");
#endif
})
