import SwiftUI

// Ascend's palette, carried over from the Flutter app.
extension Color {
    static let ascendBackground = Color(red: 20 / 255, green: 23 / 255, blue: 26 / 255)
    static let ascendSurface = Color(red: 32 / 255, green: 47 / 255, blue: 57 / 255)
    static let ascendCard = Color(red: 40 / 255, green: 46 / 255, blue: 52 / 255)
    static let ascendCream = Color(red: 247 / 255, green: 243 / 255, blue: 237 / 255)
    static let ascendMuted = Color(red: 211 / 255, green: 211 / 255, blue: 211 / 255)
    static let ascendRed = Color(red: 194 / 255, green: 0, blue: 0)
    static let ascendGold = Color(red: 189 / 255, green: 155 / 255, blue: 22 / 255)
}

// Merriweather Sans, scaled with Dynamic Type. Sizes follow the Flutter theme.
extension Font {
    private static let family = "MerriweatherSans-SemiBold"

    static func ascend(_ size: CGFloat, relativeTo style: Font.TextStyle = .body) -> Font {
        .custom(family, size: size, relativeTo: style)
    }

    static let ascendTitle = ascend(24, relativeTo: .title)
    static let ascendHeadline = ascend(16, relativeTo: .headline)
    static let ascendBody = ascend(14, relativeTo: .body)
    static let ascendCaption = ascend(11, relativeTo: .caption)
}
