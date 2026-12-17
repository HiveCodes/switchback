import SwiftUI
import SwitchbackKit

struct OnboardingView: View {
    let onFinish: () -> Void
    @State private var page = 0

    private struct Page {
        let seed: String, symbol: String, title: String, body: String
    }

    private let pages = [
        Page(seed: "onboarding-discover", symbol: "safari", title: "Find your next trail",
             body: "Browse hand-picked routes with honest stats: length, climbing, difficulty and the shape of the ground."),
        Page(seed: "onboarding-map", symbol: "map", title: "See it on the map",
             body: "Every route drawn on an open map, coloured by difficulty. Tap a line to preview it."),
        Page(seed: "onboarding-record", symbol: "record.circle", title: "Record your hike",
             body: "Track distance, time and climbing as you walk. Your hikes stay on your phone."),
    ]

    var body: some View {
        VStack(spacing: 0) {
            TabView(selection: $page) {
                ForEach(Array(pages.enumerated()), id: \.offset) { index, p in
                    VStack(spacing: Theme.Spacing.l) {
                        ContourArt(seed: p.seed, levels: 12, showsTrail: false)
                            .overlay {
                                Image(systemName: p.symbol)
                                    .font(.system(size: 64, weight: .semibold))
                                    .foregroundStyle(.white)
                                    .padding(36)
                                    .background(Theme.pine, in: Circle())
                                    .shadow(radius: 12, y: 6)
                            }
                            .clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
                            .frame(maxHeight: 380)
                        VStack(spacing: Theme.Spacing.s) {
                            Text(p.title).font(.largeTitle.bold()).foregroundStyle(Theme.ink).multilineTextAlignment(.center)
                            Text(p.body).font(.body).foregroundStyle(Theme.inkMuted).multilineTextAlignment(.center)
                        }
                        Spacer(minLength: 0)
                    }
                    .padding(.horizontal, Theme.Spacing.l)
                    .padding(.top, Theme.Spacing.l)
                    .tag(index)
                }
            }
            // The system page dots are white and vanish on the light background, so draw our own.
            .tabViewStyle(.page(indexDisplayMode: .never))

            ZStack {
                HStack(spacing: Theme.Spacing.s) {
                    ForEach(pages.indices, id: \.self) { index in
                        Capsule()
                            .fill(index == page ? Theme.pine : Theme.outline)
                            .frame(width: index == page ? 22 : 8, height: 8)
                    }
                }
                .animation(.snappy, value: page)
                .accessibilityElement()
                .accessibilityLabel("Page \(page + 1) of \(pages.count)")
                HStack {
                    Button("Skip", action: onFinish)
                        .foregroundStyle(Theme.inkMuted)
                        .opacity(page == pages.count - 1 ? 0 : 1)
                        .disabled(page == pages.count - 1)
                    Spacer()
                }
            }
            .padding(.horizontal, Theme.Spacing.l)
            Button(page == pages.count - 1 ? "Get started" : "Next") {
                if page == pages.count - 1 { onFinish() } else { withAnimation { page += 1 } }
            }
            .buttonStyle(PrimaryButtonStyle())
            .padding(Theme.Spacing.l)
            .accessibilityIdentifier("onboardingNext")
        }
        .screenBackground()
    }
}
