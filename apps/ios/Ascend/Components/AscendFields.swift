import SwiftUI

/// A labelled text field in the app's style.
struct AscendTextField: View {
    let title: String
    @Binding var text: String
    var keyboard: UIKeyboardType = .default
    var contentType: UITextContentType?

    var body: some View {
        TextField(title, text: $text)
            .keyboardType(keyboard)
            .textContentType(contentType)
            .textInputAutocapitalization(keyboard == .emailAddress ? .never : .sentences)
            .autocorrectionDisabled(keyboard == .emailAddress)
            .fieldStyle()
    }
}

/// A password field with a show/hide toggle.
struct PasswordField: View {
    let title: String
    @Binding var text: String
    var contentType: UITextContentType = .password
    @State private var visible = false

    var body: some View {
        HStack {
            Group {
                if visible { TextField(title, text: $text) } else { SecureField(title, text: $text) }
            }
            .textContentType(contentType)
            .textInputAutocapitalization(.never)
            .autocorrectionDisabled()
            Button {
                visible.toggle()
            } label: {
                Image(systemName: visible ? "eye.slash" : "eye")
                    .foregroundStyle(Color.ascendMuted)
            }
            .accessibilityLabel(visible ? "Hide password" : "Show password")
        }
        .fieldStyle()
    }
}

/// Full-width primary button with a spinner while busy.
struct PrimaryButton: View {
    let title: String
    var busy = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            ZStack {
                Text(title).opacity(busy ? 0 : 1)
                if busy { ProgressView().tint(Color.ascendCream) }
            }
            .font(.ascendHeadline)
            .frame(maxWidth: .infinity, minHeight: 32)
        }
        .buttonStyle(.borderedProminent)
        .tint(.ascendRed)
    }
}

private extension View {
    func fieldStyle() -> some View {
        padding(14)
            .background(Color.ascendCard, in: RoundedRectangle(cornerRadius: 12))
            .foregroundStyle(Color.ascendCream)
    }
}
