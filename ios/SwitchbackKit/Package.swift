// swift-tools-version:5.9
import PackageDescription

// Platform-independent core of the Switchback iOS app: models, dataset loading, search,
// geometry, formatting and track processing. Foundation only, so it builds and tests on Linux.
let package = Package(
    name: "SwitchbackKit",
    platforms: [.iOS(.v17), .macOS(.v14)],
    products: [.library(name: "SwitchbackKit", targets: ["SwitchbackKit"])],
    targets: [
        .target(name: "SwitchbackKit"),
        .testTarget(name: "SwitchbackKitTests", dependencies: ["SwitchbackKit"]),
    ]
)
