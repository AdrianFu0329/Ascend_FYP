import SwiftUI

struct RegisterView: View {
    @Bindable var model: AuthViewModel

    var body: some View {
        AuthPage {
            Text("We'll email you a link to verify your address before you can sign in.")
                .font(.ascendBody)
                .foregroundStyle(Color.ascendMuted)
                .frame(maxWidth: .infinity, alignment: .leading)

            AscendTextField(title: "Username", text: $model.username, contentType: .nickname)
            AscendTextField(title: "Email", text: $model.registerEmail,
                            keyboard: .emailAddress, contentType: .username)
            PasswordField(title: "Password", text: $model.registerPassword, contentType: .newPassword)
            Text("At least 6 characters")
                .font(.ascendCaption)
                .foregroundStyle(Color.ascendMuted)
                .frame(maxWidth: .infinity, alignment: .leading)
            PasswordField(title: "Confirm password", text: $model.confirmPassword, contentType: .newPassword)

            if let match = model.passwordsMatch {
                Label(match ? "Passwords match" : "Passwords do not match",
                      systemImage: match ? "checkmark.circle" : "xmark.circle")
                    .font(.ascendCaption)
                    .foregroundStyle(match ? Color.green : Color.ascendRed)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }

            PrimaryButton(title: "Create account", busy: model.busy) {
                Task { await model.register() }
            }
            .disabled(!model.canRegister)
            .padding(.top, 8)
        }
        .navigationTitle("Create account")
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(Color.ascendSurface, for: .navigationBar)
    }
}
