// swift-tools-version: 6.0
import PackageDescription

let package = Package(
    name: "OpenBuds",
    platforms: [.macOS(.v15)],
    targets: [
        .executableTarget(name: "OpenBuds"),
        .testTarget(name: "OpenBudsTests", dependencies: ["OpenBuds"]),
    ],
    swiftLanguageModes: [.v5]
)
