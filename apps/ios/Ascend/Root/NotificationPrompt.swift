import SwiftUI
import UserNotifications

/// Explains why Ascend wants notifications and asks once. If the user already
/// said no, the button opens Settings instead.
struct NotificationPrompt: View {
    @State private var status: UNAuthorizationStatus?
    @State private var dismissed = false
    @Environment(\.openURL) private var openURL

    var body: some View {
        Group {
            if let status, status == .notDetermined || status == .denied, !dismissed {
                VStack(alignment: .leading, spacing: 8) {
                    Label("Notifications are off", systemImage: "bell.slash")
                        .font(.ascendHeadline)
                    Text("Turn them on to hear about new messages, join requests and your group's events.")
                        .font(.ascendBody)
                        .foregroundStyle(Color.ascendMuted)
                    HStack {
                        Spacer()
                        Button("Not now") { dismissed = true }
                        Button(status == .denied ? "Open settings" : "Turn on") {
                            Task { await turnOn(status) }
                        }
                        .buttonStyle(.borderedProminent)
                    }
                    .font(.ascendBody)
                }
                .foregroundStyle(Color.ascendCream)
                .padding(16)
                .background(Color.ascendCard, in: RoundedRectangle(cornerRadius: 12))
                .padding(16)
            }
        }
        .task { await refresh() }
    }

    private func refresh() async {
        status = await UNUserNotificationCenter.current().notificationSettings().authorizationStatus
    }

    private func turnOn(_ current: UNAuthorizationStatus) async {
        if current == .denied {
            if let url = URL(string: UIApplication.openNotificationSettingsURLString) { openURL(url) }
            return
        }
        let granted = (try? await UNUserNotificationCenter.current()
            .requestAuthorization(options: [.alert, .badge, .sound])) ?? false
        if granted { UIApplication.shared.registerForRemoteNotifications() }
        await refresh()
    }
}
