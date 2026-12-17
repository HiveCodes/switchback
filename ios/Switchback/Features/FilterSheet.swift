import SwiftUI
import SwitchbackKit

struct FilterSheet: View {
    @Binding var filter: TrailFilter
    @Environment(TrailStore.self) private var store
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            Form {
                Section("Difficulty") {
                    chipRow(Difficulty.allCases, selection: $filter.difficulties, label: \.label)
                }
                Section("Route type") {
                    chipRow(RouteType.allCases, selection: $filter.routeTypes, label: \.label)
                }
                Section("Length") {
                    slider("At least", value: $filter.minLengthMeters, range: 0...lengthCap, step: 1000, unsetAt: 0) { Format.distance($0) }
                    slider("At most", value: $filter.maxLengthMeters, range: 0...lengthCap, step: 1000, unsetAt: lengthCap) { Format.distance($0) }
                }
                Section("Climbing") {
                    slider("At most", value: $filter.maxElevationGainMeters, range: 0...gainCap, step: 50, unsetAt: gainCap) { Format.elevation($0) }
                }
                if !store.allTags.isEmpty {
                    Section("Features") {
                        FlowTags(tags: Array(store.allTags.prefix(12)), selection: $filter.tags)
                    }
                }
            }
            .scrollContentBackground(.hidden)
            .screenBackground()
            .navigationTitle("Filters")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("Reset") {
                        let q = filter.query, s = filter.sort
                        filter = TrailFilter(query: q, sort: s)
                    }
                    .disabled(filter.activeCount == 0)
                }
                ToolbarItem(placement: .topBarTrailing) { Button("Done") { dismiss() }.fontWeight(.semibold) }
            }
        }
    }

    private var lengthCap: Double { max(1000, (store.maxLengthMeters / 1000).rounded(.up) * 1000) }
    private var gainCap: Double { max(100, (store.maxGainMeters / 50).rounded(.up) * 50) }

    private func chipRow<T: Identifiable & Hashable>(_ items: [T], selection: Binding<Set<T>>, label: KeyPath<T, String>) -> some View {
        HStack {
            ForEach(items) { item in
                let on = selection.wrappedValue.contains(item)
                Button {
                    if on { selection.wrappedValue.remove(item) } else { selection.wrappedValue.insert(item) }
                } label: {
                    Text(item[keyPath: label]).font(.subheadline.weight(.medium)).lineLimit(1).minimumScaleFactor(0.8)
                        .padding(.horizontal, 12).padding(.vertical, 8)
                        .foregroundStyle(on ? Color.white : Theme.ink)
                        .background(on ? Theme.pine : Theme.outline.opacity(0.5), in: Capsule())
                }
                .buttonStyle(.plain)
            }
        }
    }

    private func slider(_ title: String, value: Binding<Double?>, range: ClosedRange<Double>, step: Double,
                        unsetAt: Double, format: @escaping (Double) -> String) -> some View {
        let current = Binding<Double>(
            get: { value.wrappedValue ?? unsetAt },
            set: { value.wrappedValue = $0 == unsetAt ? nil : $0 })
        return VStack(alignment: .leading) {
            HStack {
                Text(title)
                Spacer()
                Text(value.wrappedValue.map(format) ?? "Any").foregroundStyle(Theme.inkMuted).monospacedDigit()
            }
            Slider(value: current, in: range, step: step)
        }
    }
}

private struct FlowTags: View {
    let tags: [String]
    @Binding var selection: Set<String>

    var body: some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: 96), spacing: 8)], alignment: .leading, spacing: 8) {
            ForEach(tags, id: \.self) { tag in
                let on = selection.contains(tag)
                Button {
                    if on { selection.remove(tag) } else { selection.insert(tag) }
                } label: {
                    Text(tag).font(.subheadline).lineLimit(1)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                        .foregroundStyle(on ? Color.white : Theme.ink)
                        .background(on ? Theme.pine : Theme.outline.opacity(0.5), in: Capsule())
                }
                .buttonStyle(.plain)
            }
        }
    }
}
