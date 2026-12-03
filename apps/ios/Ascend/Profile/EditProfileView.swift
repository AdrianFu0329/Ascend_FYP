import PhotosUI
import SwiftUI

struct EditProfileView: View {
    @State private var model: EditProfileViewModel
    @State private var pickedPhoto: PhotosPickerItem?
    @Environment(\.dismiss) private var dismiss

    init(service: ProfileService) {
        _model = State(initialValue: EditProfileViewModel(service: service))
    }

    var body: some View {
        let photoURL = model.photoURL
        let uploading = model.uploadingPicture
        Form {
            Section {
                PhotosPicker(selection: $pickedPhoto, matching: .images) {
                    PictureLabel(photoURL: photoURL, uploading: uploading)
                }
                .disabled(model.uploadingPicture)
                .accessibilityLabel("Change profile picture")
                .frame(maxWidth: .infinity)
                .listRowBackground(Color.clear)
            }

            Section {
                TextField("Username", text: $model.displayName)
                    .textContentType(.nickname)
                TextField("Bio", text: $model.description, axis: .vertical)
                    .lineLimit(3...6)
            } footer: {
                Text(model.nameProblem ?? model.descriptionProblem
                     ?? "\(model.description.trimmingCharacters(in: .whitespacesAndNewlines).count)/\(ProfileForms.maxDescription)")
                    .foregroundStyle(model.nameProblem ?? model.descriptionProblem == nil ? Color.ascendMuted : Color.ascendRed)
            }

            Section {
                LabeledContent("Email", value: model.email ?? "No email")
                if model.hasPassword {
                    NavigationLink("Change password", value: ProfileRoute.changePassword)
                }
            } footer: {
                Text(model.hasPassword
                     ? "Only you can see your email."
                     : "Only you can see your email. You sign in with Google, so your password is managed by Google.")
            }
        }
        .font(.ascendBody)
        .scrollContentBackground(.hidden)
        .background(Color.ascendBackground.ignoresSafeArea())
        .navigationTitle("Edit profile")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .confirmationAction) {
                if model.saving {
                    ProgressView()
                } else {
                    Button("Save") { Task { await model.save() } }.disabled(!model.canSave)
                }
            }
        }
        .redacted(reason: model.loading ? .placeholder : [])
        .onChange(of: pickedPhoto) { _, item in
            guard let item else { return }
            Task {
                if let data = try? await item.loadTransferable(type: Data.self) {
                    await model.changePicture(data)
                } else {
                    model.message = "That picture couldn't be opened. Try another one."
                }
                pickedPhoto = nil
            }
        }
        .onChange(of: model.saved) { _, saved in if saved { dismiss() } }
        .alert(model.message ?? "", isPresented: messageShown) { Button("OK", role: .cancel) {} }
        .task { await model.observe() }
    }

    private var messageShown: Binding<Bool> {
        Binding(get: { model.message != nil }, set: { if !$0 { model.message = nil } })
    }
}

/// The picture with a camera badge, dimmed while uploading.
private struct PictureLabel: View {
    let photoURL: URL?
    let uploading: Bool

    var body: some View {
        ZStack(alignment: .bottomTrailing) {
            Avatar(url: photoURL, size: 112)
            Image(systemName: "camera.fill")
                .font(.footnote)
                .foregroundStyle(Color.ascendCream)
                .frame(width: 34, height: 34)
                .background(Color.ascendRed, in: Circle())
        }
        .overlay {
            if uploading {
                Circle().fill(Color.ascendBackground.opacity(0.6))
                ProgressView().tint(.ascendCream)
            }
        }
    }
}
