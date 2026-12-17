import SwiftUI
import SwitchbackKit

@main
struct SwitchbackApp: App {
    @State private var trails = TrailStore()
    @State private var saved = SavedStore()
    @State private var hikes = HikeStore()
    @State private var location: LocationService
    @State private var recorder: Recorder
    @State private var router = Router()
    @AppStorage("onboardingComplete") private var onboardingComplete = false

    init() {
        let service = LocationService()
        _location = State(initialValue: service)
        _recorder = State(initialValue: Recorder(location: service))
    }

    var body: some Scene {
        WindowGroup {
            Group {
                if onboardingComplete {
                    RootView()
                } else {
                    OnboardingView { onboardingComplete = true }
                }
            }
            .environment(trails)
            .environment(saved)
            .environment(hikes)
            .environment(location)
            .environment(recorder)
            .environment(router)
            .tint(Theme.pine)
        }
    }
}

struct RootView: View {
    @Environment(Router.self) private var router

    var body: some View {
        @Bindable var router = router
        TabView(selection: $router.tab) {
            ExploreView()
                .tabItem { Label("Explore", systemImage: "safari") }
                .tag(Router.Tab.explore)
            MapScreen()
                .tabItem { Label("Map", systemImage: "map") }
                .tag(Router.Tab.map)
            RecordView()
                .tabItem { Label("Record", systemImage: "record.circle") }
                .tag(Router.Tab.record)
            SavedView()
                .tabItem { Label("Saved", systemImage: "bookmark") }
                .tag(Router.Tab.saved)
        }
    }
}
