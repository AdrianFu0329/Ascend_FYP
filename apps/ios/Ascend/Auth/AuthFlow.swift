import SwiftUI

/// The signed-out screens: welcome (sign in), register, forgot password.
struct AuthFlow: View {
    @State private var model: AuthViewModel

    init(auth: AuthService) {
        _model = State(initialValue: AuthViewModel(auth: auth))
    }

    var body: some View {
        NavigationStack(path: $model.path) {
            WelcomeView(model: model)
                .navigationDestination(for: AuthRoute.self) { route in
                    switch route {
                    case .register: RegisterView(model: model)
                    case .forgotPassword: ForgotPasswordView(model: model)
                    }
                }
        }
        .alert(alertTitle, isPresented: alertShown, presenting: model.alert) { alert in
            switch alert {
            case .offerResend:
                Button("Send link") { Task { await model.resendVerification() } }
                Button("Not now", role: .cancel) { Task { await model.declineResend() } }
            case .info, .error:
                Button("OK", role: .cancel) {}
            }
        } message: { alert in
            switch alert {
            case .offerResend: Text("Your email isn't verified yet. Send another verification link?")
            case .info(_, let text): Text(text)
            case .error(let text): Text(text)
            }
        }
    }

    private var alertTitle: String {
        switch model.alert {
        case .offerResend: "Verify your email"
        case .info(let title, _): title
        case .error: "Couldn't sign in"
        case nil: ""
        }
    }

    /// Dismissing an alert clears it, except offerResend, whose buttons decide.
    private var alertShown: Binding<Bool> {
        Binding(
            get: { model.alert != nil },
            set: { shown in if !shown, model.alert != .offerResend { model.alert = nil } }
        )
    }
}

/// Shared page layout: dark background, scrolling column.
struct AuthPage<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        ScrollView {
            VStack(spacing: 16) { content }
                .padding(24)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(Color.ascendBackground.ignoresSafeArea())
    }
}
