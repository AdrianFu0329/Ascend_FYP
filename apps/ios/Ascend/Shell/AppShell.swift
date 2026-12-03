import SwiftUI

/// The signed-in app: a tab bar with the five tabs. Each tab is a placeholder
/// until its milestone (docs/native-migration.md, section 4).
struct AppShell: View {
    @Bindable var env: AppEnvironment
    @State private var selection: Tab = .home

    var body: some View {
        TabView(selection: $selection) {
            ForEach(Tab.allCases) { tab in
                content(for: tab)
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

    @ViewBuilder
    private func content(for tab: Tab) -> some View {
        if tab == .profile {
            ProfileTab(service: env.profiles) { Task { await env.auth.signOut() } }
                .id(env.profiles.myUid) // a different account gets a fresh tab
        } else {
            // Placeholders until their milestones.
            NavigationStack {
                ZStack {
                    Color.ascendBackground.ignoresSafeArea()
                    Text(tab.title)
                        .font(.ascendTitle)
                        .foregroundStyle(Color.ascendCream)
                }
                .safeAreaInset(edge: .top) { if tab == .home { NotificationPrompt() } }
                .navigationTitle(tab.title)
                .toolbarBackground(Color.ascendSurface, for: .navigationBar)
            }
        }
    }
}
