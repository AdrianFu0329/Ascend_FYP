import SwiftUI

/// A round profile picture, with the default picture while loading or when there is none.
struct Avatar: View {
    let url: URL?
    let size: CGFloat

    var body: some View {
        AsyncImage(url: url) { phase in
            if let image = phase.image {
                image.resizable().scaledToFill()
            } else {
                Image("DefaultProfile").resizable().scaledToFill()
            }
        }
        .frame(width: size, height: size)
        .background(Color.ascendCard)
        .clipShape(Circle())
    }
}
