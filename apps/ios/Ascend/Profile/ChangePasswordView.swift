import SwiftUI

struct ChangePasswordView: View {
    @State private var model: ChangePasswordViewModel
    @Environment(\.dismiss) private var dismiss

    init(service: ProfileService) {
        _model = State(initialValue: ChangePasswordViewModel(service: service))
    }

    var body: some View {
        AuthPage {
            Text("Enter your current password, then choose a new one.")
                .font(.ascendBody)
                .foregroundStyle(Color.ascendMuted)
                .frame(maxWidth: .infinity, alignment: .leading)
            PasswordField(title: "Current password", text: $model.current)
            PasswordField(title: "New password", text: $model.new, contentType: .newPassword)
            Text("At least \(ProfileForms.minPassword) characters")
                .font(.ascendCaption)
                .foregroundStyle(Color.ascendMuted)
                .frame(maxWidth: .infinity, alignment: .leading)
            PasswordField(title: "Confirm new password", text: $model.confirm, contentType: .newPassword)
            if let message = model.problem ?? model.error {
                Text(message)
                    .font(.ascendCaption)
                    .foregroundStyle(Color.ascendRed)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            PrimaryButton(title: "Change password", busy: model.busy) {
                Task { await model.submit() }
            }
            .disabled(!model.canSubmit)
            .padding(.top, 8)
        }
        .navigationTitle("Change password")
        .navigationBarTitleDisplayMode(.inline)
        .alert("Password changed", isPresented: .constant(model.done)) {
            Button("OK") { dismiss() }
        } message: {
            Text("Use your new password next time you sign in.")
        }
    }
}
