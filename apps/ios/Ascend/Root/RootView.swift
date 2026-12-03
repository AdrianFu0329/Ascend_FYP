import SwiftUI

/// Picks the screen for the session: splash while Firebase restores it,
/// the sign-in flow when signed out, the app when signed in.
struct RootView: View {
    let env: AppEnvironment

    var body: some View {
        Group {
            switch env.session {
            case .loading:
                SplashView()
            case .signedOut:
                AuthFlow(auth: env.auth)
            case .signedIn(_, let name):
                AppShell(env: env, displayName: name)
            }
        }
        .animation(.default, value: env.session)
        .task { await env.observeSession() }
    }
}

struct SplashView: View {
    var body: some View {
        ZStack {
            Color.ascendBackground.ignoresSafeArea()
            Image("AscendLogo").resizable().scaledToFit().frame(width: 140)
        }
    }
}
