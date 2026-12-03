import SwiftUI

/// A profile page. Your own shows the menu and "Edit profile"; anyone else's shows Follow.
struct ProfileView: View {
    @State private var model: ProfileViewModel
    var onOpenMenu: (() -> Void)?

    init(service: ProfileService, uid: String, onOpenMenu: (() -> Void)? = nil) {
        _model = State(initialValue: ProfileViewModel(service: service, uid: uid))
        self.onOpenMenu = onOpenMenu
    }

    private let columns = Array(repeating: GridItem(.flexible(), spacing: 2), count: 3)

    var body: some View {
        Group {
            if model.loading {
                ProgressView().tint(.ascendCream)
            } else if let profile = model.profile {
                ScrollView {
                    header(profile)
                    if model.posts.isEmpty {
                        Text(model.isMe ? "Your posts will appear here." : "No posts yet.")
                            .font(.ascendBody)
                            .foregroundStyle(Color.ascendMuted)
                            .padding(32)
                    } else {
                        LazyVGrid(columns: columns, spacing: 2) {
                            ForEach(model.posts) { PostTile(post: $0) }
                        }
                        Text("~ No more posts for now ~")
                            .font(.ascendCaption)
                            .foregroundStyle(Color.ascendMuted)
                            .padding(.vertical, 16)
                    }
                }
            } else {
                Text(model.error ?? ProfileViewModel.notFound)
                    .font(.ascendBody)
                    .foregroundStyle(Color.ascendMuted)
                    .multilineTextAlignment(.center)
                    .padding(32)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.ascendBackground.ignoresSafeArea())
        .navigationTitle(model.profile?.displayName ?? "Profile")
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(Color.ascendBackground, for: .navigationBar)
        .toolbar {
            if let onOpenMenu {
                ToolbarItem(placement: .topBarLeading) {
                    Button(action: onOpenMenu) { Image(systemName: "line.3.horizontal") }
                        .accessibilityLabel("Menu")
                }
            }
        }
        .alert("Couldn't update", isPresented: messageShown) {
            Button("OK", role: .cancel) {}
        } message: { Text(model.message ?? "") }
        .task { await model.observe() }
    }

    private var messageShown: Binding<Bool> {
        Binding(get: { model.message != nil }, set: { if !$0 { model.message = nil } })
    }

    @ViewBuilder
    private func header(_ profile: Profile) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Avatar(url: profile.photoURL, size: 84)
                    .accessibilityLabel("Profile picture of \(profile.displayName)")
                Spacer()
                NavigationLink(value: ProfileRoute.follows(uid: profile.uid, showFollowing: false)) {
                    Stat(count: profile.followers.count, label: "Followers")
                }
                NavigationLink(value: ProfileRoute.follows(uid: profile.uid, showFollowing: true)) {
                    Stat(count: profile.following.count, label: "Following")
                }
                .padding(.leading, 16)
            }
            Text(profile.displayName)
                .font(.ascendTitle)
                .foregroundStyle(Color.ascendCream)
                .padding(.top, 8)
            Text(ProfileForms.shownDescription(profile.description, isMe: model.isMe))
                .font(.ascendBody)
                .foregroundStyle(Color.ascendMuted)
            actionButton
                .padding(.top, 12)
            Divider().overlay(Color.ascendCard).padding(.top, 12)
        }
        .padding(.horizontal, 16)
        .padding(.top, 8)
    }

    @ViewBuilder
    private var actionButton: some View {
        if model.isMe {
            NavigationLink(value: ProfileRoute.editProfile) {
                Text("Edit profile").font(.ascendHeadline).frame(maxWidth: .infinity, minHeight: 28)
            }
            .buttonStyle(.bordered)
            .tint(.ascendCream)
        } else if model.isFollowing {
            Button { Task { await model.toggleFollow() } } label: {
                Text("Following").font(.ascendHeadline).frame(maxWidth: .infinity, minHeight: 28)
            }
            .buttonStyle(.bordered)
            .tint(.ascendCream)
            .disabled(model.followBusy)
        } else {
            Button { Task { await model.toggleFollow() } } label: {
                Text("Follow").font(.ascendHeadline).frame(maxWidth: .infinity, minHeight: 28)
            }
            .buttonStyle(.borderedProminent)
            .tint(.ascendRed)
            .disabled(model.followBusy)
        }
    }
}

private struct Stat: View {
    let count: Int
    let label: String

    var body: some View {
        VStack(spacing: 2) {
            Text("\(count)").font(.ascendHeadline).foregroundStyle(Color.ascendCream)
            Text(label).font(.ascendCaption).foregroundStyle(Color.ascendMuted)
        }
        .accessibilityElement(children: .combine)
        .accessibilityHint("Shows the list")
    }
}

/// A square grid tile: the post's first image, or a play symbol for videos. Opens in M3.
private struct PostTile: View {
    let post: PostSummary

    var body: some View {
        Color.ascendCard
            .aspectRatio(1, contentMode: .fit)
            .overlay {
                if let url = post.thumbnailURL {
                    AsyncImage(url: url) { $0.resizable().scaledToFill() } placeholder: { Color.ascendCard }
                }
            }
            .overlay {
                if post.isVideo {
                    Image(systemName: "play.circle.fill").font(.largeTitle).foregroundStyle(Color.ascendCream)
                }
            }
            .clipped()
            .accessibilityLabel(post.isVideo ? "Video: \(post.title)" : (post.title.isEmpty ? "Post" : post.title))
    }
}
