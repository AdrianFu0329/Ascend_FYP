import SwiftUI

struct FollowListView: View {
    @State private var model: FollowListViewModel
    @State private var showFollowing: Bool

    init(service: ProfileService, uid: String, showFollowing: Bool) {
        _model = State(initialValue: FollowListViewModel(service: service, uid: uid))
        _showFollowing = State(initialValue: showFollowing)
    }

    var body: some View {
        let people = showFollowing ? model.following : model.followers
        VStack(spacing: 0) {
            Picker("List", selection: $showFollowing) {
                Text("Followers (\(model.followers.count))").tag(false)
                Text("Following (\(model.following.count))").tag(true)
            }
            .pickerStyle(.segmented)
            .padding()

            if model.loading {
                ProgressView().tint(.ascendCream).frame(maxHeight: .infinity)
            } else if let error = model.error {
                message(error)
            } else if people.isEmpty {
                message(showFollowing ? "Not following anyone yet." : "No followers yet.")
            } else {
                List(people) { person in
                    NavigationLink(value: ProfileRoute.user(uid: person.uid)) {
                        HStack(spacing: 12) {
                            Avatar(url: person.photoURL, size: 44)
                            VStack(alignment: .leading) {
                                Text(person.displayName).font(.ascendHeadline).foregroundStyle(Color.ascendCream)
                                if !person.description.isEmpty {
                                    Text(person.description).font(.ascendCaption)
                                        .foregroundStyle(Color.ascendMuted).lineLimit(1)
                                }
                            }
                        }
                    }
                    .listRowBackground(Color.ascendBackground)
                }
                .listStyle(.plain)
                .scrollContentBackground(.hidden)
            }
        }
        .background(Color.ascendBackground.ignoresSafeArea())
        .navigationTitle("Connections")
        .navigationBarTitleDisplayMode(.inline)
        .task { await model.load() }
    }

    private func message(_ text: String) -> some View {
        Text(text).font(.ascendBody).foregroundStyle(Color.ascendMuted).frame(maxHeight: .infinity)
    }
}
