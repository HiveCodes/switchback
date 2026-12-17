import SwiftUI
import SwitchbackKit

struct SavedView: View {
    @Environment(TrailStore.self) private var store
    @Environment(SavedStore.self) private var saved
    @Environment(HikeStore.self) private var hikes
    @State private var section = Section.saved

    enum Section: String, CaseIterable { case saved = "Saved", history = "History" }

    private var savedTrails: [Trail] { saved.ids.compactMap(store.trail(id:)) }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                Picker("Section", selection: $section) {
                    ForEach(Section.allCases, id: \.self) { Text($0.rawValue).tag($0) }
                }
                .pickerStyle(.segmented)
                .padding(Theme.Spacing.m)

                ScrollView {
                    LazyVStack(spacing: Theme.Spacing.m) {
                        switch section {
                        case .saved: savedList
                        case .history: historyList
                        }
                    }
                    .padding(.horizontal, Theme.Spacing.m)
                }
            }
            .screenBackground()
            .navigationTitle("Saved")
            .navigationDestination(for: Trail.self) { TrailDetailView(trail: $0) }
        }
    }

    @ViewBuilder private var savedList: some View {
        if savedTrails.isEmpty {
            ContentUnavailableView("No saved trails", systemImage: "bookmark",
                                   description: Text("Tap the bookmark on a trail to keep it here."))
        } else {
            ForEach(savedTrails) { trail in
                NavigationLink(value: trail) { TrailCard(trail: trail) }.buttonStyle(.plain)
            }
        }
    }

    @ViewBuilder private var historyList: some View {
        if hikes.hikes.isEmpty {
            ContentUnavailableView("No hikes yet", systemImage: "figure.hiking",
                                   description: Text("Hikes you record appear here."))
        } else {
            ForEach(hikes.hikes) { hike in
                HikeRow(hike: hike)
                    .contextMenu {
                        Button(role: .destructive) { hikes.delete(id: hike.id) } label: { Label("Delete", systemImage: "trash") }
                    }
            }
        }
    }
}

struct HikeRow: View {
    let hike: RecordedHike

    var body: some View {
        HStack(spacing: Theme.Spacing.m) {
            LiveTrackView(points: hike.points, reference: [])
                .frame(width: 84, height: 84)
                .background(Theme.artBackground, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
            VStack(alignment: .leading, spacing: 4) {
                Text(hike.name).font(.headline).foregroundStyle(Theme.ink)
                Text(hike.startedAt.formatted(date: .abbreviated, time: .shortened)).font(.caption).foregroundStyle(Theme.inkMuted)
                Text("\(Format.distance(hike.distanceMeters))  ·  \(Format.duration(millis: hike.movingMillis))  ·  \(Format.elevation(hike.elevationGainMeters)) gain")
                    .font(.subheadline).foregroundStyle(Theme.inkMuted)
            }
            Spacer(minLength: 0)
        }
        .padding(Theme.Spacing.s + 4)
        .cardStyle()
    }
}
