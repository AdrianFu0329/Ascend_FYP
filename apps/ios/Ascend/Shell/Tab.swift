import Foundation

/// The five top-level destinations, in the Flutter app's order.
enum Tab: String, CaseIterable, Identifiable {
    case home, messages, create, community, profile

    var id: Self { self }

    var title: String {
        switch self {
        case .home: "Home"
        case .messages: "Messages"
        case .create: "Create"
        case .community: "Community"
        case .profile: "Profile"
        }
    }

    /// SF Symbol for the tab bar.
    var symbol: String {
        switch self {
        case .home: "house"
        case .messages: "bubble.left.and.bubble.right"
        case .create: "plus.circle"
        case .community: "person.3"
        case .profile: "person.crop.circle"
        }
    }

    /// The tab a push notification's `data.type` opens (docs/native-migration.md).
    static func forPushType(_ type: String?) -> Tab {
        switch type {
        case "chat": .messages
        case "group": .community
        default: .home
        }
    }
}
