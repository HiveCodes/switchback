import SwiftUI
import SwitchbackKit

struct ExploreView: View {
    @Environment(TrailStore.self) private var store
    @Environment(LocationService.self) private var location
    @State private var filter = TrailFilter()
    @State private var showFilters = false

    private var results: [TrailResult] { store.results(for: filter, near: location.coordinate) }

    var body: some View {
        NavigationStack {
            ScrollView {
                LazyVStack(spacing: Theme.Spacing.m) {
                    if let error = store.loadError {
                        Text(error).foregroundStyle(.red)
                    }
                    HStack {
                        Text("\(results.count) \(results.count == 1 ? "trail" : "trails")")
                            .font(.subheadline).foregroundStyle(Theme.inkMuted)
                        Spacer()
                        sortMenu
                    }
                    ForEach(results) { result in
                        NavigationLink(value: result.trail) {
                            TrailCard(trail: result.trail, distanceAway: result.distanceMeters)
                        }
                        .buttonStyle(.plain)
                    }
                    if results.isEmpty && store.loadError == nil {
                        ContentUnavailableView("No trails match", systemImage: "mountain.2",
                                               description: Text("Try a different search or clear a filter."))
                    }
                    if !store.attribution.isEmpty {
                        Text(store.attribution).font(.caption2).foregroundStyle(Theme.inkMuted).multilineTextAlignment(.center)
                            .padding(.top, Theme.Spacing.s)
                    }
                }
                .padding(.horizontal, Theme.Spacing.m)
            }
            .screenBackground()
            .navigationTitle("Explore")
            .navigationDestination(for: Trail.self) { TrailDetailView(trail: $0) }
            .searchable(text: $filter.query, prompt: "Search trails, places, features")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button { showFilters = true } label: {
                        Image(systemName: filter.activeCount > 0 ? "line.3.horizontal.decrease.circle.fill" : "line.3.horizontal.decrease.circle")
                    }
                    .accessibilityLabel("Filters")
                    .accessibilityIdentifier("filterButton")
                }
            }
            .sheet(isPresented: $showFilters) {
                FilterSheet(filter: $filter)
                    .presentationDetents([.large, .medium])
            }
            .onChange(of: filter.sort) { _, sort in
                if sort == .nearby { location.requestAccess() }
            }
        }
    }

    private var sortMenu: some View {
        Menu {
            Picker("Sort", selection: $filter.sort) {
                ForEach(TrailSort.allCases) { Text($0.label).tag($0) }
            }
        } label: {
            Label(filter.sort.label, systemImage: "arrow.up.arrow.down").font(.subheadline)
        }
    }
}

struct TrailCard: View {
    let trail: Trail
    var distanceAway: Double?

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            ContourArt(seed: trail.id, path: trail.path)
                .frame(height: 150)
                .overlay(alignment: .topLeading) { DifficultyBadge(difficulty: trail.difficulty).padding(10) }
                .overlay(alignment: .topTrailing) {
                    if let d = distanceAway {
                        Text("\(Format.distance(d)) away")
                            .font(.caption.weight(.semibold))
                            .padding(.horizontal, 10).padding(.vertical, 4)
                            .background(.ultraThinMaterial, in: Capsule())
                            .padding(10)
                    }
                }
                .clipped()
            VStack(alignment: .leading, spacing: Theme.Spacing.s) {
                Text(trail.name).font(.headline).foregroundStyle(Theme.ink).multilineTextAlignment(.leading)
                Text(trail.region).font(.subheadline).foregroundStyle(Theme.inkMuted).lineLimit(1)
                HStack {
                    StatTile(value: Format.distance(trail.lengthMeters), label: "Length", symbol: "ruler")
                    StatTile(value: Format.elevation(trail.elevationGainMeters), label: "Gain", symbol: "arrow.up.right")
                    StatTile(value: Format.duration(minutes: trail.estimatedMinutes), label: "Est. time", symbol: "clock")
                }
                .padding(.top, 2)
            }
            .padding(Theme.Spacing.m)
        }
        .cardStyle()
        .clipShape(RoundedRectangle(cornerRadius: Theme.cardRadius, style: .continuous))
        .accessibilityElement(children: .combine)
    }
}
