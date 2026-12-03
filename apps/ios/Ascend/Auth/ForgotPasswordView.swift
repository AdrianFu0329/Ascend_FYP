import SwiftUI

struct ForgotPasswordView: View {
    @Bindable var model: AuthViewModel

    var body: some View {
        AuthPage {
            Text("Enter your account's email and we'll send you a link to choose a new password.")
                .font(.ascendBody)
                .foregroundStyle(Color.ascendMuted)
                .frame(maxWidth: .infinity, alignment: .leading)
            AscendTextField(title: "Account email", text: $model.resetEmail,
                            keyboard: .emailAddress, contentType: .username)
            PrimaryButton(title: "Send reset email", busy: model.busy) {
                Task { await model.sendPasswordReset() }
            }
            .disabled(!model.canSendReset)
        }
        .navigationTitle("Reset password")
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(Color.ascendSurface, for: .navigationBar)
    }
}
