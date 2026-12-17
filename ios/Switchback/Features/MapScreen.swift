import CoreLocation
import MapLibre
import SwiftUI
import SwitchbackKit

/// Map tab: every trail drawn on an open vector map, coloured by difficulty. Tap a line to select it.
struct MapScreen: View {
    @Environment(TrailStore.self) private var store
    @Environment(LocationService.self) private var location
    @State private var selectedID: String?
    @State private var detail: Trail?
    @State private var region: String?

    private var selected: Trail? { selectedID.flatMap(store.trail(id:)) }

    /// Regions in dataset order. The trails span several continents, so the map frames one region at a time.
    private var regions: [String] {
        var seen = Set<String>()
        return store.trails.map(\.region).filter { seen.insert($0).inserted }
    }

    /// The region nearest the user when we know where they are, otherwise the first one.
    private var defaultRegion: String? {
        guard let here = location.coordinate else { return regions.first }
        return store.trails.min { Geo.distance(here, $0.trailhead) < Geo.distance(here, $1.trailhead) }?.region
    }

    var body: some View {
        NavigationStack {
            ZStack(alignment: .bottom) {
                TrailMapView(trails: store.trails, focusRegion: region ?? defaultRegion,
                             showsUserLocation: location.isAuthorized, selectedID: $selectedID)
                    .ignoresSafeArea(edges: .top)
                    .accessibilityIdentifier("trailMap")

                VStack(spacing: Theme.Spacing.s) {
                    if let trail = selected {
                        Button { detail = trail } label: { MapCard(trail: trail) }
                            .buttonStyle(.plain)
                            .transition(.move(edge: .bottom).combined(with: .opacity))
                    }
                }
                .padding(.horizontal, Theme.Spacing.m)
                .padding(.bottom, 40)  // keep the MapLibre logo and attribution button visible
            }
            .animation(.snappy, value: selectedID)
            .overlay(alignment: .top) {
                VStack(alignment: .leading, spacing: 6) {
                    HStack(alignment: .top) {
                        regionMenu
                        Spacer(minLength: Theme.Spacing.s)
                        legend
                    }
                    Text(MapAttribution.text)
                        .font(.caption2)
                        .foregroundStyle(Theme.ink)
                        .padding(.horizontal, 8).padding(.vertical, 3)
                        .background(.ultraThinMaterial, in: Capsule())
                }
                .padding(.horizontal, Theme.Spacing.s).padding(.top, 4)
            }
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(item: $detail) { TrailDetailView(trail: $0) }
        }
    }

    private var regionMenu: some View {
        Menu {
            ForEach(regions, id: \.self) { r in
                Button { selectedID = nil; region = r } label: {
                    if r == (region ?? defaultRegion) { Label(r, systemImage: "checkmark") } else { Text(r) }
                }
            }
        } label: {
            HStack(spacing: 6) {
                Image(systemName: "mountain.2.fill").foregroundStyle(Theme.pine)
                Text(Self.shortName(region ?? defaultRegion ?? "Trails")).lineLimit(1)
                Image(systemName: "chevron.down").font(.caption2.weight(.bold))
            }
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(Theme.ink)
            .padding(.horizontal, 12).padding(.vertical, 8)
            .background(.regularMaterial, in: Capsule())
        }
        .accessibilityLabel("Region")
        .accessibilityIdentifier("regionMenu")
    }

    /// "Marin and the Bay Area, California" -> "Marin and the Bay Area".
    static func shortName(_ region: String) -> String {
        region.split(separator: ",").first.map(String.init) ?? region
    }

    private var legend: some View {
        HStack(spacing: 10) {
            ForEach(Difficulty.allCases) { d in
                HStack(spacing: 4) {
                    Circle().fill(Theme.difficulty(d)).frame(width: 8, height: 8)
                    Text(d.label).font(.caption2.weight(.medium)).foregroundStyle(Theme.ink)
                }
            }
        }
        .padding(.horizontal, 10).padding(.vertical, 9)
        .background(.regularMaterial, in: Capsule())
    }
}

enum MapAttribution {
    static let text = "© OpenFreeMap © OpenMapTiles © OpenStreetMap contributors"
}

struct MapCard: View {
    let trail: Trail
    var body: some View {
        HStack(spacing: Theme.Spacing.m) {
            ContourArt(seed: trail.id, path: trail.path, levels: 8)
                .frame(width: 84, height: 84)
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
            VStack(alignment: .leading, spacing: 4) {
                HStack {
                    Text(trail.name).font(.headline).foregroundStyle(Theme.ink).lineLimit(2).multilineTextAlignment(.leading)
                }
                DifficultyBadge(difficulty: trail.difficulty)
                Text("\(Format.distance(trail.lengthMeters))  ·  \(Format.elevation(trail.elevationGainMeters)) gain")
                    .font(.subheadline).foregroundStyle(Theme.inkMuted)
            }
            Spacer(minLength: 0)
            Image(systemName: "chevron.right").foregroundStyle(Theme.inkMuted)
        }
        .padding(Theme.Spacing.s + 4)
        .cardStyle()
        .shadow(color: .black.opacity(0.15), radius: 10, y: 4)
    }
}

/// MapLibre Native wrapped for SwiftUI. Trails are one GeoJSON source with a line layer per difficulty.
struct TrailMapView: UIViewRepresentable {
    // Keyless OpenFreeMap styles: a light and a dark base map.
    static let lightStyleURL = URL(string: "https://tiles.openfreemap.org/styles/liberty")!
    static let darkStyleURL = URL(string: "https://tiles.openfreemap.org/styles/dark")!
    static func styleURL(dark: Bool) -> URL { dark ? darkStyleURL : lightStyleURL }

    let trails: [Trail]
    /// Region whose trails the camera frames; changing it moves the camera.
    var focusRegion: String?
    var showsUserLocation = false
    @Binding var selectedID: String?

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    func makeUIView(context: Context) -> MLNMapView {
        let dark = context.environment.colorScheme == .dark
        let map = MLNMapView(frame: .zero, styleURL: Self.styleURL(dark: dark))
        context.coordinator.dark = dark
        map.delegate = context.coordinator
        map.automaticallyAdjustsContentInset = false
        map.showsUserLocation = showsUserLocation
        map.logoView.isHidden = false
        map.attributionButton.tintColor = UIColor(named: "Pine")
        let tap = UITapGestureRecognizer(target: context.coordinator, action: #selector(Coordinator.handleTap(_:)))
        for recognizer in map.gestureRecognizers ?? [] where recognizer is UITapGestureRecognizer {
            tap.require(toFail: recognizer)
        }
        map.addGestureRecognizer(tap)
        context.coordinator.map = map
        return map
    }

    func updateUIView(_ map: MLNMapView, context: Context) {
        context.coordinator.parent = self
        let dark = context.environment.colorScheme == .dark
        if dark != context.coordinator.dark {
            // Appearance changed: swap the base map. Trail layers are re-added when the new style loads.
            context.coordinator.dark = dark
            context.coordinator.styleWillChange()
            map.styleURL = Self.styleURL(dark: dark)
        }
        // Only show the user's position once they have granted access; never prompt from the map.
        if map.showsUserLocation != showsUserLocation { map.showsUserLocation = showsUserLocation }
        context.coordinator.applyFocus()
        context.coordinator.applySelection()
    }

    final class Coordinator: NSObject, MLNMapViewDelegate {
        static let sourceID = "trails"
        static let selectedLayerID = "trails-selected"
        var parent: TrailMapView
        var dark = false
        weak var map: MLNMapView?
        private var styleLoaded = false
        private var lastFocusedRegion: String??
        private var lastAppliedSelection: String??

        init(_ parent: TrailMapView) { self.parent = parent }

        private var layerIDs: [String] { Difficulty.allCases.map { "trails-\($0.rawValue)" } + [Self.selectedLayerID] }

        func styleWillChange() { styleLoaded = false }

        func mapView(_ mapView: MLNMapView, didFinishLoading style: MLNStyle) {
            styleLoaded = true
            let features: [MLNPolylineFeature] = parent.trails.compactMap { trail in
                guard trail.path.count > 1 else { return nil }
                var coords = trail.path.map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lng) }
                let f = MLNPolylineFeature(coordinates: &coords, count: UInt(coords.count))
                f.attributes = ["id": trail.id, "difficulty": trail.difficulty.rawValue]
                return f
            }
            let source = MLNShapeSource(identifier: Self.sourceID, features: features, options: nil)
            style.addSource(source)

            // Add above the road labels' base so lines stay readable; the style's symbol layers remain on top.
            for d in Difficulty.allCases {
                let casing = MLNLineStyleLayer(identifier: "casing-\(d.rawValue)", source: source)
                casing.predicate = NSPredicate(format: "difficulty == %@", d.rawValue)
                casing.lineColor = NSExpression(forConstantValue: dark ? UIColor.black.withAlphaComponent(0.6) : UIColor.white.withAlphaComponent(0.9))
                casing.lineWidth = NSExpression(forConstantValue: 6)
                casing.lineCap = NSExpression(forConstantValue: "round")
                casing.lineJoin = NSExpression(forConstantValue: "round")
                style.addLayer(casing)
                let layer = MLNLineStyleLayer(identifier: "trails-\(d.rawValue)", source: source)
                layer.predicate = NSPredicate(format: "difficulty == %@", d.rawValue)
                layer.lineColor = NSExpression(forConstantValue: Theme.difficultyUIColor(d, style: dark ? .dark : .light))
                layer.lineWidth = NSExpression(forConstantValue: 3.5)
                layer.lineCap = NSExpression(forConstantValue: "round")
                layer.lineJoin = NSExpression(forConstantValue: "round")
                style.addLayer(layer)
            }
            let selected = MLNLineStyleLayer(identifier: Self.selectedLayerID, source: source)
            selected.predicate = NSPredicate(format: "id == %@", "")
            selected.lineColor = NSExpression(forConstantValue: UIColor(named: "Ember") ?? .orange)
            selected.lineWidth = NSExpression(forConstantValue: 6)
            selected.lineCap = NSExpression(forConstantValue: "round")
            selected.lineJoin = NSExpression(forConstantValue: "round")
            style.addLayer(selected)

            applyFocus(animated: false)
            lastAppliedSelection = nil
            applySelection()
        }

        func applySelection() {
            guard styleLoaded, let style = map?.style else { return }
            let id = parent.selectedID
            if let last = lastAppliedSelection, last == id { return }
            lastAppliedSelection = .some(id)
            (style.layer(withIdentifier: Self.selectedLayerID) as? MLNLineStyleLayer)?.predicate =
                NSPredicate(format: "id == %@", id ?? "")
            if let id, let trail = parent.trails.first(where: { $0.id == id }) { fit(trail) }
        }

        private func bounds(of coords: [Coordinate]) -> MLNCoordinateBounds? {
            guard let minLat = coords.map(\.lat).min(), let maxLat = coords.map(\.lat).max(),
                  let minLng = coords.map(\.lng).min(), let maxLng = coords.map(\.lng).max() else { return nil }
            return MLNCoordinateBounds(sw: CLLocationCoordinate2D(latitude: minLat, longitude: minLng),
                                       ne: CLLocationCoordinate2D(latitude: maxLat, longitude: maxLng))
        }

        /// Frames every trail in the focused region (or all trails when there is no region).
        func applyFocus(animated: Bool = true) {
            guard styleLoaded, let map else { return }
            let region = parent.focusRegion
            if let last = lastFocusedRegion, last == region { return }
            lastFocusedRegion = .some(region)
            let trails = region.map { r in parent.trails.filter { $0.region == r } } ?? parent.trails
            guard let b = bounds(of: trails.flatMap(\.path)) else { return }
            map.setVisibleCoordinateBounds(b, edgePadding: UIEdgeInsets(top: 130, left: 40, bottom: 120, right: 40),
                                           animated: animated, completionHandler: nil)
        }

        private func fit(_ trail: Trail) {
            guard let map, let b = bounds(of: trail.path) else { return }
            map.setVisibleCoordinateBounds(b, edgePadding: UIEdgeInsets(top: 130, left: 50, bottom: 250, right: 50),
                                           animated: true, completionHandler: nil)
        }

        @objc func handleTap(_ gesture: UITapGestureRecognizer) {
            guard let map = gesture.view as? MLNMapView else { return }
            let point = gesture.location(in: map)
            let rect = CGRect(x: point.x - 22, y: point.y - 22, width: 44, height: 44)
            let features = map.visibleFeatures(in: rect, styleLayerIdentifiers: Set(layerIDs))
            let id = features.compactMap { $0.attribute(forKey: "id") as? String }.first
            DispatchQueue.main.async { self.parent.selectedID = id }
        }
    }
}
