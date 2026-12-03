import Foundation

/// Profile form rules, free of UI so they can be unit tested. Same rules as Android.
enum ProfileForms {
    static let maxName = 30
    static let maxDescription = 150
    static let minPassword = 6

    private static func trimmed(_ s: String) -> String { s.trimmingCharacters(in: .whitespacesAndNewlines) }

    /// Why this display name can't be saved, or nil if it can.
    static func nameProblem(_ name: String) -> String? {
        if trimmed(name).isEmpty { return "Enter a username." }
        if trimmed(name).count > maxName { return "Usernames can be at most \(maxName) characters." }
        return nil
    }

    static func descriptionProblem(_ description: String) -> String? {
        trimmed(description).count > maxDescription ? "Bios can be at most \(maxDescription) characters." : nil
    }

    /// Why this password change can't be submitted, or nil if it can. Empty fields give no message.
    static func passwordProblem(current: String, new: String, confirm: String) -> String? {
        if new.isEmpty { return nil }
        if new.count < minPassword { return "Passwords need at least \(minPassword) characters." }
        if !confirm.isEmpty && confirm != new { return "Passwords do not match" }
        if !current.isEmpty && current == new { return "Choose a password different from your current one." }
        return nil
    }

    static func canChangePassword(current: String, new: String, confirm: String) -> Bool {
        !current.isEmpty && !new.isEmpty && confirm == new
            && passwordProblem(current: current, new: new, confirm: confirm) == nil
    }

    /// The description shown under a name: a prompt on your own empty profile.
    static func shownDescription(_ description: String, isMe: Bool) -> String {
        if !trimmed(description).isEmpty { return description }
        return isMe ? "Empty~~ Add one today!" : "No bio yet."
    }
}
