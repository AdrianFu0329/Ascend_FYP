@testable import Ascend
import Foundation
import Testing

struct TabTests {
    @Test func pushTypesOpenTheMatchingTab() {
        #expect(Tab.forPushType("chat") == .messages)
        #expect(Tab.forPushType("group") == .community)
        #expect(Tab.forPushType("") == .home)
        #expect(Tab.forPushType(nil) == .home)
    }

    @Test func tabsKeepTheFlutterOrder() {
        #expect(Tab.allCases.map(\.title) == ["Home", "Messages", "Create", "Community", "Profile"])
    }

    @Test func venueDataIsBundled() throws {
        // Tests run inside the app, so Bundle.main is Ascend.app.
        let url = try #require(Bundle.main.url(forResource: "sports_venues_my", withExtension: "json"))
        #expect(try Data(contentsOf: url).count > 1_000_000)
    }
}
