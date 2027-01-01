import CoreText
import SwiftUI

// The Android app's Material 3 Expressive theme: same colours, type scale, corner radii and springs.

extension Color {
    init(_ rgb: UInt32) {
        self.init(.sRGB, red: Double(rgb >> 16 & 0xFF) / 255, green: Double(rgb >> 8 & 0xFF) / 255, blue: Double(rgb & 0xFF) / 255)
    }
}

struct Palette {
    let primary, onPrimary, primaryContainer, onPrimaryContainer: Color
    let background, onSurface, onSurfaceVariant: Color
    let surfaceLowest, surfaceContainer, surfaceHigh, surfaceHighest: Color
    let outline, errorContainer, onErrorContainer, inverseSurface, inverseOnSurface: Color

    // Accents outside the Material scheme: the lime pop and the soft tints.
    let lime = Color(0xD4F55C), onLime = Color(0x1D2600)
    let pink, onPink, sky, onSky, success, onSuccess: Color
    /// Outline of the sticker-style drawings and chunky borders.
    let ink: Color
    /// Fill of the drawn earbuds.
    let budFill: Color

    static let light = Palette(
        primary: Color(0x5B3FD6), onPrimary: .white, primaryContainer: Color(0xE4DCFF), onPrimaryContainer: Color(0x1E0B5E),
        background: Color(0xFBF8FF), onSurface: Color(0x1B1A21), onSurfaceVariant: Color(0x4F4B5C),
        surfaceLowest: .white, surfaceContainer: Color(0xF1ECF8), surfaceHigh: Color(0xEDE7F6), surfaceHighest: Color(0xE7E0EC),
        outline: Color(0x79747E), errorContainer: Color(0xFFDAD6), onErrorContainer: Color(0x690005),
        inverseSurface: Color(0x1B1A21), inverseOnSurface: Color(0xF4EFF4),
        pink: Color(0xFFD8EC), onPink: Color(0x3D0A2A), sky: Color(0xCDEBFF), onSky: Color(0x0B2A40),
        success: Color(0xD3F2D0), onSuccess: Color(0x1E4620), ink: Color(0x1B1A21), budFill: .white
    )

    static let dark = Palette(
        primary: Color(0xC9BEFF), onPrimary: Color(0x2E1A8A), primaryContainer: Color(0x4A2FC4), onPrimaryContainer: Color(0xE4DCFF),
        background: Color(0x131218), onSurface: Color(0xE6E0EC), onSurfaceVariant: Color(0xCAC4D6),
        surfaceLowest: Color(0x2B2833), surfaceContainer: Color(0x211F27), surfaceHigh: Color(0x2B2833), surfaceHighest: Color(0x36333E),
        outline: Color(0x938F99), errorContainer: Color(0x93000A), onErrorContainer: Color(0xFFDAD6),
        inverseSurface: Color(0xE6E0EC), inverseOnSurface: Color(0x1B1A21),
        pink: Color(0x5C2546), onPink: Color(0xFFD8EC), sky: Color(0x1D4560), onSky: Color(0xCDEBFF),
        success: Color(0x23502A), onSuccess: Color(0xD3F2D0), ink: Color(0xE6E0EC), budFill: Color(0xF4F0FA)
    )
}

extension EnvironmentValues {
    /// Follows the system's light/dark setting.
    var palette: Palette { colorScheme == .dark ? .dark : .light }
}

// MARK: - Type

/// Bricolage Grotesque for headings, Figtree for everything else. Both are variable fonts, so each
/// weight is one instance of the same file.
struct TypeStyle: Hashable {
    enum Face { case heading, body }
    var face: Face
    var size: CGFloat
    var weight: CGFloat
    var tracking: CGFloat = 0
    var lineHeight: CGFloat

    private static func display(_ size: CGFloat, _ weight: CGFloat = 800, _ tracking: CGFloat = -0.03) -> TypeStyle {
        TypeStyle(face: .heading, size: size, weight: weight, tracking: size * tracking, lineHeight: 1.05)
    }
    private static func body(_ size: CGFloat, _ weight: CGFloat = 400, _ line: CGFloat = 1.42) -> TypeStyle {
        TypeStyle(face: .body, size: size, weight: weight, lineHeight: line)
    }

    static let displayLarge = display(46, 800, -0.04)
    static let displayMedium = display(40, 800, -0.037)
    static let displaySmall = display(34, 800, -0.035)
    static let headlineMedium = display(32)
    static let headlineSmall = display(20, 700, -0.01)
    static let titleLarge = display(18, 700, -0.01)
    static let titleMedium = body(16, 700, 1.3)
    static let titleSmall = body(15, 700, 1.3)
    static let bodyLarge = body(16)
    static let bodyMedium = body(15)
    static let bodySmall = body(13, 400, 1.35)
    static let labelLarge = body(15, 700, 1.2)
    static let labelMedium = body(13, 700, 1.2)
    static let labelSmall = body(12, 600, 1.2)

    func weight(_ w: CGFloat) -> TypeStyle { var s = self; s.weight = w; return s }

    /// Both fonts are 1.2 em tall; this makes up the difference to the style's line height.
    var lineSpacing: CGFloat { size * (lineHeight - 1.2) }

    var font: Font { Fonts.font(self) }
}

private enum Fonts {
    private static let heading = descriptor("bricolage_grotesque")
    private static let body = descriptor("figtree")
    private nonisolated(unsafe) static var cache: [TypeStyle: Font] = [:]

    private static func descriptor(_ name: String) -> CTFontDescriptor? {
        var url = Bundle.main.url(forResource: name, withExtension: "ttf", subdirectory: "Fonts")
        #if DEBUG
        // Unit tests run without an app bundle.
        url = url ?? URL(filePath: #filePath).appending(path: "../../../../Resources/Fonts/\(name).ttf").standardizedFileURL
        #endif
        return url.flatMap { CTFontManagerCreateFontDescriptorsFromURL($0 as CFURL) as? [CTFontDescriptor] }?.first
    }

    private static func axis(_ tag: String) -> NSNumber { NSNumber(value: tag.utf8.reduce(UInt32(0)) { $0 << 8 | UInt32($1) }) }

    static func font(_ style: TypeStyle) -> Font {
        if let font = cache[style] { return font }
        var axes = [axis("wght"): style.weight]
        // Large headlines use the tight, high-contrast optical size; small headings the sturdier one.
        if style.face == .heading { axes[axis("opsz")] = style.size >= 28 ? 48 : 20 }
        guard let base = style.face == .heading ? heading : body else { return .system(size: style.size) }
        let descriptor = CTFontDescriptorCreateCopyWithAttributes(base, [kCTFontVariationAttribute: axes] as CFDictionary)
        let font = Font(CTFontCreateWithFontDescriptor(descriptor, style.size, nil))
        cache[style] = font
        return font
    }
}

extension View {
    func type(_ style: TypeStyle) -> some View {
        font(style.font).tracking(style.tracking).lineSpacing(style.lineSpacing)
    }
}

// MARK: - Shape and motion

/// Circular corners like Android's `RoundedCornerShape(topStart, topEnd, bottomEnd, bottomStart)`.
func corners(_ topLeading: CGFloat, _ topTrailing: CGFloat, _ bottomTrailing: CGFloat, _ bottomLeading: CGFloat) -> UnevenRoundedRectangle {
    UnevenRoundedRectangle(
        topLeadingRadius: topLeading, bottomLeadingRadius: bottomLeading,
        bottomTrailingRadius: bottomTrailing, topTrailingRadius: topTrailing, style: .circular
    )
}

func corners(_ radius: CGFloat) -> UnevenRoundedRectangle { corners(radius, radius, radius, radius) }

/// Position in a grouped list: the outer corners are round, the inner ones tight.
func groupCorners(_ index: Int, of count: Int, outer: CGFloat = 28, inner: CGFloat = 8) -> UnevenRoundedRectangle {
    let top = index == 0 ? outer : inner
    let bottom = index == count - 1 ? outer : inner
    return corners(top, top, bottom, bottom)
}

extension Animation {
    /// A Compose spring: unit mass, given stiffness and damping ratio.
    private static func compose(stiffness: Double, ratio: Double) -> Animation {
        .interpolatingSpring(mass: 1, stiffness: stiffness, damping: 2 * ratio * stiffness.squareRoot())
    }

    // Material's expressive motion scheme.
    static let fastSpatial = compose(stiffness: 800, ratio: 0.6)
    static let defaultEffects = compose(stiffness: 1600, ratio: 1)
    static let slowEffects = compose(stiffness: 800, ratio: 1)
    /// Compose's default for expanding and shrinking.
    static let expand = compose(stiffness: 400, ratio: 1)
}
