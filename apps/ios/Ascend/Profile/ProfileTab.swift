import SwiftUI

/// Places inside the Profile tab.
enum ProfileRoute: Hashable {
    case user(uid: String)
    case follows(uid: String, showFollowing: Bool)
    case editProfile
    case changePassword
    case comingSoon(title: String, milestone: String)
}

/// The Profile tab: your profile with its menu, and everything reached from it.
struct ProfileTab: View {
    let service: ProfileService
    let onSignOut: () -> Void
    @State private var path: [ProfileRoute] = []
    @State private var menuShown = false

    var body: some View {
        NavigationStack(path: $path) {
            ProfileView(service: service, uid: service.myUid, onOpenMenu: { menuShown = true })
                .navigationDestination(for: ProfileRoute.self) { route in
                    switch route {
                    case .user(let uid):
                        ProfileView(service: service, uid: uid)
                    case .follows(let uid, let showFollowing):
                        FollowListView(service: service, uid: uid, showFollowing: showFollowing)
                    case .editProfile:
                        EditProfileView(service: service)
                    case .changePassword:
                        ChangePasswordView(service: service)
                    case .comingSoon(let title, let milestone):
                        ComingSoonView(title: title, text: "Arrives with \(milestone).")
                    }
                }
        }
        .sheet(isPresented: $menuShown) {
            ProfileMenu(
                service: service,
                onEvents: { open(.comingSoon(title: "Your events", milestone: "the Events update")) },
                onGroups: { open(.comingSoon(title: "Your groups", milestone: "the Groups update")) },
                onSignOut: {
                    menuShown = false
                    onSignOut()
                }
            )
            .presentationDetents([.medium])
            .presentationBackground(Color.ascendBackground)
        }
    }

    private func open(_ route: ProfileRoute) {
        menuShown = false
        path.append(route)
    }
}

/// The profile menu (the Flutter side menu): your events and groups, and signing out.
private struct ProfileMenu: View {
    let service: ProfileService
    let onEvents: () -> Void
    let onGroups: () -> Void
    let onSignOut: () -> Void
    @State private var confirmSignOut = false

    var body: some View {
        NavigationStack {
            List {
                Button(action: onEvents) { Label("Your events", systemImage: "calendar") }
                Button(action: onGroups) { Label("Your groups", systemImage: "person.3") }
                Section {
                    Button(role: .destructive) { confirmSignOut = true } label: {
                        Label("Sign out", systemImage: "rectangle.portrait.and.arrow.right")
                    }
                }
            }
            .font(.ascendBody)
            .tint(.ascendCream)
            .scrollContentBackground(.hidden)
            .navigationTitle("Menu")
            .navigationBarTitleDisplayMode(.inline)
            .confirmationDialog("Sign out of Ascend?", isPresented: $confirmSignOut, titleVisibility: .visible) {
                Button("Sign out", role: .destructive, action: onSignOut)
            }
        }
    }
}

private struct ComingSoonView: View {
    let title: String
    let text: String

    var body: some View {
        Text(text)
            .font(.ascendBody)
            .foregroundStyle(Color.ascendMuted)
            .multilineTextAlignment(.center)
            .padding(32)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Color.ascendBackground.ignoresSafeArea())
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
    }
}
