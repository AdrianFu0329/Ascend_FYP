import SwiftUI

struct WelcomeView: View {
    @Bindable var model: AuthViewModel

    var body: some View {
        AuthPage {
            Image("AscendLogo")
                .resizable()
                .scaledToFit()
                .frame(width: 120, height: 120)
                .padding(.top, 24)
                .accessibilityHidden(true)
            Text("Welcome to Ascend")
                .font(.ascendTitle)
                .foregroundStyle(Color.ascendCream)
            Text("Sign in to find people to play with.")
                .font(.ascendBody)
                .foregroundStyle(Color.ascendMuted)
                .padding(.bottom, 8)

            AscendTextField(title: "Email", text: $model.email,
                            keyboard: .emailAddress, contentType: .username)
            PasswordField(title: "Password", text: $model.password)
            HStack {
                Spacer()
                Button("Forgot password?") { model.openForgotPassword() }
                    .font(.ascendBody)
                    .foregroundStyle(Color.ascendCream)
            }

            PrimaryButton(title: "Sign in", busy: model.busy) {
                Task { await model.signIn() }
            }
            .disabled(!model.canSignIn)

            Button {
                Task { await model.signInWithGoogle() }
            } label: {
                HStack(spacing: 10) {
                    Image("GoogleLogo").resizable().frame(width: 20, height: 20)
                    Text("Continue with Google").font(.ascendHeadline)
                }
                .frame(maxWidth: .infinity, minHeight: 32)
            }
            .buttonStyle(.bordered)
            .tint(.ascendCream)
            .disabled(model.busy)

            HStack(spacing: 4) {
                Text("New to Ascend?").foregroundStyle(Color.ascendMuted)
                Button("Create an account") { model.path.append(.register) }
                    .foregroundStyle(Color.ascendCream)
            }
            .font(.ascendBody)
            .padding(.top, 8)
        }
        .toolbar(.hidden, for: .navigationBar)
    }
}
