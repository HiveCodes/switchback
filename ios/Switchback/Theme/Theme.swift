import SwiftUI
import SwitchbackKit
import UIKit

/// Brand colours live in `Assets.xcassets` (with dark variants); this is the one place that names them.
enum Theme {
    static let pine = Color("Pine")
    static let ember = Color("Ember")
    static let background = Color("Background")
    static let surface = Color("Surface")
    static let ink = Color("Ink")
    static let inkMuted = Color("InkMuted")
    static let outline = Color("Outline")
    static let artBackground = Color("ArtBackground")
    static let artLine = Color("ArtLine")

    static func difficulty(_ d: Difficulty) -> Color {
        switch d {
        case .easy: return Color("DifficultyEasy")
        case .moderate: return Color("DifficultyModerate")
        case .hard: return Color("DifficultyHard")
        }
    }

    /// Resolved UIKit colour for MapLibre style layers (which cannot take a SwiftUI `Color`).
    static func difficultyUIColor(_ d: Difficulty, style: UIUserInterfaceStyle) -> UIColor {
        let name: String
        switch d {
        case .easy: name = "DifficultyEasy"
        case .moderate: name = "DifficultyModerate"
        case .hard: name = "DifficultyHard"
        }
        return resolved(name, style: style)
    }

    static func uiColor(_ name: String, style: UIUserInterfaceStyle) -> UIColor { resolved(name, style: style) }

    private static func resolved(_ name: String, style: UIUserInterfaceStyle) -> UIColor {
        (UIColor(named: name) ?? .systemGreen).resolvedColor(with: UITraitCollection(userInterfaceStyle: style))
    }

    enum Spacing {
        static let xs: CGFloat = 4
        static let s: CGFloat = 8
        static let m: CGFloat = 16
        static let l: CGFloat = 24
    }

    static let cardRadius: CGFloat = 18
}

extension View {
    /// Standard card surface: surface fill, hairline outline, soft radius.
    func cardStyle() -> some View {
        background(Theme.surface, in: RoundedRectangle(cornerRadius: Theme.cardRadius, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: Theme.cardRadius, style: .continuous).stroke(Theme.outline, lineWidth: 1))
    }

    func screenBackground() -> some View {
        background(Theme.background.ignoresSafeArea())
    }
}

struct DifficultyBadge: View {
    let difficulty: Difficulty
    var body: some View {
        Text(difficulty.label)
            .font(.caption.weight(.semibold))
            .padding(.horizontal, 10).padding(.vertical, 4)
            .foregroundStyle(Theme.difficulty(difficulty))
            .background(Theme.difficulty(difficulty).opacity(0.16), in: Capsule())
    }
}

struct StatTile: View {
    let value: String
    let label: String
    var symbol: String?
    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            HStack(spacing: 4) {
                if let symbol { Image(systemName: symbol).font(.caption).foregroundStyle(Theme.pine) }
                Text(value).font(.headline.monospacedDigit()).foregroundStyle(Theme.ink)
            }
            Text(label).font(.caption).foregroundStyle(Theme.inkMuted)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

struct PrimaryButtonStyle: ButtonStyle {
    var tint: Color = Theme.ember
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.headline)
            .foregroundStyle(.white)
            .frame(maxWidth: .infinity)
            .padding(.vertical, 14)
            .background(tint, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
            .opacity(configuration.isPressed ? 0.85 : 1)
    }
}
