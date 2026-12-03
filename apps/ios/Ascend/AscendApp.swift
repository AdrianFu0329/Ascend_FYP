@preconcurrency import FirebaseCore
@preconcurrency import FirebaseMessaging
import GoogleSignIn
import SwiftUI
import UserNotifications

final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate, MessagingDelegate {
    /// Built after FirebaseApp.configure(); read by AscendApp.
    @MainActor private(set) var env: AppEnvironment!

    @MainActor
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        FirebaseApp.configure()
        #if DEBUG
        if FirebaseEmulators.requested { FirebaseEmulators.connect() }
        #endif
        env = AppEnvironment()
        UNUserNotificationCenter.current().delegate = self
        Messaging.messaging().delegate = self
        // Only registers with APNs if the user already allowed notifications;
        // NotificationPrompt asks otherwise.
        Task {
            let status = await UNUserNotificationCenter.current().notificationSettings().authorizationStatus
            if status == .authorized || status == .provisional { application.registerForRemoteNotifications() }
        }
        return true
    }

    func application(_ application: UIApplication,
                     didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        Messaging.messaging().apnsToken = deviceToken
    }

    /// A new FCM token: save it for the signed-in user.
    nonisolated func messaging(_ messaging: Messaging, didReceiveRegistrationToken fcmToken: String?) {
        guard let fcmToken else { return }
        Task { @MainActor in
            guard let env, case .signedIn(let uid, _) = env.session else { return }
            try? await env.pushTokens.save(uid: uid, token: fcmToken)
        }
    }

    /// Show pushes while the app is open, as banners.
    nonisolated func userNotificationCenter(_ center: UNUserNotificationCenter,
                                            willPresent notification: UNNotification) async
        -> UNNotificationPresentationOptions {
        [.banner, .sound, .list]
    }

    /// A tapped push opens the tab its data.type names.
    nonisolated func userNotificationCenter(_ center: UNUserNotificationCenter,
                                            didReceive response: UNNotificationResponse) async {
        let type = response.notification.request.content.userInfo["type"] as? String
        await MainActor.run { env?.requestedTab = Tab.forPushType(type) }
    }
}

@main
struct AscendApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate

    var body: some Scene {
        WindowGroup {
            RootView(env: appDelegate.env)
                .preferredColorScheme(.dark)
                .tint(.ascendRed)
                .onOpenURL { GIDSignIn.sharedInstance.handle($0) }
        }
    }
}
