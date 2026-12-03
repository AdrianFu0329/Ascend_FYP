import SwiftUI

/// The signed-in app: a tab bar with the five tabs. Each tab is a placeholder
/// until its milestone (docs/native-migration.md, section 4).
struct AppShell: View {
    @Bindable var env: AppEnvironment
    let displayName: String?
    @State private var selection: Tab = .home

    var body: some View {
        TabView(selection: $selection) {
            ForEach(Tab.allCases) { tab in
                NavigationStack {
                    ZStack {
                        Color.ascendBackground.ignoresSafeArea()
                        VStack(spacing: 16) {
                            Text(tab.title)
                                .font(.ascendTitle)
                                .foregroundStyle(Color.ascendCream)
                            if tab == .profile { profilePlaceholder }
                        }
                    }
                    .safeAreaInset(edge: .top) { if tab == .home { NotificationPrompt() } }
                    .navigationTitle(tab.title)
                    .toolbarBackground(Color.ascendSurface, for: .navigationBar)
                }
                .tabItem { Label(tab.title, systemImage: tab.symbol) }
                .tag(tab)
            }
        }
        .onChange(of: env.requestedTab, initial: true) { _, tab in
            guard let tab else { return }
            selection = tab
            env.requestedTab = nil
        }
    }

    private var profilePlaceholder: some View {
        VStack(spacing: 12) {
            Text("Signed in" + (displayName.map { " as \($0)" } ?? ""))
                .font(.ascendBody)
                .foregroundStyle(Color.ascendMuted)
            Button("Sign out") { Task { await env.auth.signOut() } }
                .buttonStyle(.bordered)
        }
    }
}
