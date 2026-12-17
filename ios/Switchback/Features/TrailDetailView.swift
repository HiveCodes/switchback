import Charts
import SwiftUI
import SwitchbackKit

struct TrailDetailView: View {
    let trail: Trail
    @Environment(SavedStore.self) private var saved
    @Environment(Router.self) private var router
    @Environment(Recorder.self) private var recorder
    @State private var confirmReplace = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Theme.Spacing.l) {
                // Runs under the status bar and floating buttons, so keep the trail clear of them.
                ContourArt(seed: trail.id, path: trail.path, levels: 12, trailTopInset: 70)
                    .frame(height: 300)
                    .overlay(alignment: .bottomLeading) {
                        DifficultyBadge(difficulty: trail.difficulty).padding(Theme.Spacing.m)
                    }

                VStack(alignment: .leading, spacing: Theme.Spacing.l) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(trail.name).font(.title.bold()).foregroundStyle(Theme.ink)
                        Label(trail.region, systemImage: "mappin.and.ellipse").font(.subheadline).foregroundStyle(Theme.inkMuted)
                    }

                    Grid(horizontalSpacing: Theme.Spacing.m, verticalSpacing: Theme.Spacing.m) {
                        GridRow {
                            StatTile(value: Format.distance(trail.lengthMeters), label: "Length", symbol: "ruler")
                            StatTile(value: Format.elevation(trail.elevationGainMeters), label: "Elevation gain", symbol: "arrow.up.right")
                        }
                        GridRow {
                            StatTile(value: Format.duration(minutes: trail.estimatedMinutes), label: "Est. time", symbol: "clock")
                            StatTile(value: trail.routeType.label, label: "Route type", symbol: trail.routeType.symbol)
                        }
                        GridRow {
                            StatTile(value: Format.elevation(trail.maxElevationMeters), label: "Highest point", symbol: "triangle")
                            StatTile(value: Format.elevation(trail.minElevationMeters), label: "Lowest point", symbol: "arrow.down.to.line")
                        }
                    }
                    .padding(Theme.Spacing.m)
                    .cardStyle()

                    section("Elevation") {
                        ElevationChart(profile: trail.elevationProfile)
                            .frame(height: 190)
                    }

                    section("About this trail") {
                        Text(trail.summary).font(.body).foregroundStyle(Theme.ink)
                    }

                    if !trail.tags.isEmpty {
                        section("Features") {
                            ScrollView(.horizontal, showsIndicators: false) {
                              HStack {
                                ForEach(trail.tags, id: \.self) { tag in
                                    Text(tag).font(.subheadline)
                                        .padding(.horizontal, 12).padding(.vertical, 6)
                                        .background(Theme.pine.opacity(0.12), in: Capsule())
                                        .foregroundStyle(Theme.pine)
                                }
                              }
                            }
                        }
                    }

                    section("Photos") {
                        ZStack {
                            RoundedRectangle(cornerRadius: 14, style: .continuous)
                                .strokeBorder(Theme.outline, style: StrokeStyle(lineWidth: 1.5, dash: [6, 5]))
                            VStack(spacing: 6) {
                                Image(systemName: "photo.on.rectangle.angled").font(.title2)
                                Text("Trail photos from the community will appear here.").font(.footnote).multilineTextAlignment(.center)
                            }
                            .foregroundStyle(Theme.inkMuted).padding()
                        }
                        .frame(height: 110)
                    }

                    if !trail.source.isEmpty {
                        Text("Source: \(trail.source)").font(.caption).foregroundStyle(Theme.inkMuted)
                    }
                }
                .padding(.horizontal, Theme.Spacing.m)
                .padding(.bottom, 100)
            }
        }
        .ignoresSafeArea(edges: .top)
        .screenBackground()
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button { saved.toggle(trail.id) } label: {
                    Image(systemName: saved.isSaved(trail.id) ? "bookmark.fill" : "bookmark")
                }
                .accessibilityLabel(saved.isSaved(trail.id) ? "Remove from saved" : "Save trail")
            }
        }
        .safeAreaInset(edge: .bottom) {
            Button { startHike() } label: { Label("Start hike", systemImage: "figure.hiking") }
                .buttonStyle(PrimaryButtonStyle())
                .padding(.horizontal, Theme.Spacing.m).padding(.vertical, Theme.Spacing.s)
                .background(.bar)
                .accessibilityIdentifier("startHike")
        }
        .alert("Already recording", isPresented: $confirmReplace) {
            Button("OK", role: .cancel) { router.tab = .record }
        } message: {
            Text("Finish or discard your current recording first.")
        }
    }

    private func startHike() {
        if recorder.isActive {
            confirmReplace = true
        } else {
            router.pendingRecordingTrail = trail
            router.tab = .record
        }
    }

    private func section<Content: View>(_ title: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: Theme.Spacing.s) {
            Text(title).font(.headline).foregroundStyle(Theme.ink)
            content()
        }
    }
}

/// Elevation profile with `AreaMark` + `LineMark`; drag across it to read distance and height.
struct ElevationChart: View {
    let profile: [ElevationSample]
    @State private var selected: ElevationSample?

    private var yDomain: ClosedRange<Double> {
        let values = profile.map(\.elevationMeters)
        guard let lo = values.min(), let hi = values.max() else { return 0...1 }
        let pad = max((hi - lo) * 0.15, 5)
        return (lo - pad)...(hi + pad)
    }

    var body: some View {
        if profile.count < 2 {
            Text("No elevation data").font(.footnote).foregroundStyle(Theme.inkMuted)
        } else {
            Chart {
                ForEach(profile, id: \.distanceMeters) { s in
                    AreaMark(x: .value("Distance", s.distanceMeters / 1000),
                             yStart: .value("Base", yDomain.lowerBound),
                             yEnd: .value("Elevation", s.elevationMeters))
                        .foregroundStyle(LinearGradient(colors: [Theme.pine.opacity(0.45), Theme.pine.opacity(0.04)], startPoint: .top, endPoint: .bottom))
                    LineMark(x: .value("Distance", s.distanceMeters / 1000), y: .value("Elevation", s.elevationMeters))
                        .foregroundStyle(Theme.pine)
                        .lineStyle(StrokeStyle(lineWidth: 2.5, lineJoin: .round))
                }
                if let s = selected {
                    RuleMark(x: .value("Distance", s.distanceMeters / 1000))
                        .foregroundStyle(Theme.ember.opacity(0.7))
                        .annotation(position: .top, spacing: 4, overflowResolution: .init(x: .fit(to: .chart), y: .disabled)) {
                            VStack(spacing: 0) {
                                Text(Format.elevation(s.elevationMeters)).font(.caption.bold())
                                Text(Format.distance(s.distanceMeters)).font(.caption2).foregroundStyle(Theme.inkMuted)
                            }
                            .padding(.horizontal, 8).padding(.vertical, 4)
                            .background(Theme.surface, in: RoundedRectangle(cornerRadius: 8))
                            .overlay(RoundedRectangle(cornerRadius: 8).stroke(Theme.outline))
                        }
                    PointMark(x: .value("Distance", s.distanceMeters / 1000), y: .value("Elevation", s.elevationMeters))
                        .foregroundStyle(Theme.ember)
                        .symbolSize(70)
                }
            }
            .chartYScale(domain: yDomain)
            .chartXAxis {
                AxisMarks(values: .automatic(desiredCount: 5)) { v in
                    AxisGridLine().foregroundStyle(Theme.outline)
                    AxisValueLabel { if let km = v.as(Double.self) { Text("\(km, specifier: "%.1f") km") } }
                }
            }
            .chartYAxis {
                AxisMarks(position: .leading, values: .automatic(desiredCount: 4)) { v in
                    AxisGridLine().foregroundStyle(Theme.outline)
                    AxisValueLabel { if let m = v.as(Double.self) { Text("\(Int(m)) m") } }
                }
            }
            .chartOverlay { proxy in
                GeometryReader { geo in
                    Rectangle().fill(.clear).contentShape(Rectangle())
                        .gesture(
                            DragGesture(minimumDistance: 0)
                                .onChanged { value in
                                    guard let plot = proxy.plotFrame else { return }
                                    let x = value.location.x - geo[plot].origin.x
                                    if let km: Double = proxy.value(atX: x) { selected = nearest(toMeters: km * 1000) }
                                }
                                .onEnded { _ in selected = nil }
                        )
                }
            }
            .accessibilityLabel("Elevation profile")
        }
    }

    private func nearest(toMeters m: Double) -> ElevationSample? {
        profile.min { abs($0.distanceMeters - m) < abs($1.distanceMeters - m) }
    }
}
