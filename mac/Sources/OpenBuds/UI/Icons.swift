import SwiftUI

/// Line icons drawn on a 24-unit grid; the foreground style tints them.
struct BudsIcon {
    let path: Path
    var stroke: CGFloat? = 2.2

    init(_ d: String, _ stroke: CGFloat? = 2.2) {
        path = Path(svg: d)
        self.stroke = stroke
    }

    static let bluetooth = BudsIcon("M7 7l10 10-5 5V2l5 5L7 17")
    static let arrowForward = BudsIcon("M5 12h14M13 6l6 6-6 6", 2.6)
    static let arrowOut = BudsIcon("M7 17L17 7M9 7h8v8", 2.4)
    static let info = BudsIcon("M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 8v5M12 16.5v.5")
    static let plus = BudsIcon("M12 5v14M5 12h14")
    static let check = BudsIcon("M5 12l5 5 9-10", 3.2)
    static let chevronDown = BudsIcon("M6 9l6 6 6-6", 2.6)
    static let power = BudsIcon("M12 3v8M7 6.5a7.5 7.5 0 1 0 10 0")
    static let earbuds = BudsIcon("M8 4a4 4 0 0 0-4 4c0 1.5.8 2.8 2 3.5V19a1.5 1.5 0 0 0 3 0v-7M16 4a4 4 0 0 1 4 4c0 1.5-.8 2.8-2 3.5V19a1.5 1.5 0 0 1-3 0v-7", 2)
    static let device = BudsIcon("M7 3h10a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM11 18h2", 2)
    static let bolt = BudsIcon("M13 2L4 14h7l-1 8 9-12h-7z", nil)

    static let noiseOff = BudsIcon("M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM5.6 5.6l12.8 12.8")
    static let noiseANC = BudsIcon("M12 3l7 3v6c0 4.5-3 7.5-7 9-4-1.5-7-4.5-7-9V6z")
    static let noiseTransparent = BudsIcon("M3 12c2-4 5-6 9-6s7 2 9 6c-2 4-5 6-9 6s-7-2-9-6zM12 9.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z")
    static let gamepad = BudsIcon("M6 9h4M8 7v4M15 9.5h.01M18 8h.01M7 4h10a5 5 0 0 1 5 5v4.5a3.5 3.5 0 0 1-6.2 2.2L14 14h-4l-1.8 1.7A3.5 3.5 0 0 1 2 13.5V9a5 5 0 0 1 5-5z")
    static let music = BudsIcon("M9 18V6l10-2v12M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0zM19 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z")
    static let mic = BudsIcon("M12 3a3 3 0 0 0-3 3v6a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3zM5 11a7 7 0 0 0 14 0M12 18v3")
    static let wind = BudsIcon("M3 8h11a3 3 0 1 0-3-3M3 12h16a3 3 0 1 1-3 3M3 16h8")
    static let play = BudsIcon("M7 5v14l11-7z")
    static let phone = BudsIcon("M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2z")
    static let devices = BudsIcon("M3 5h11v8H3zM7 17h3M17 8h4v12h-4zM19 17h.01")

    static let tapDouble = BudsIcon("M8 12h.01M16 12h.01", 5)
    static let tapTriple = BudsIcon("M5 12h.01M12 12h.01M19 12h.01", 5)
    static let tapHold = BudsIcon("M6 12h12", 5)

    static let home = BudsIcon("M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z")
    static let sound = BudsIcon("M4 10v4M8 6v12M12 3v18M16 7v10M20 10v4")
    static let touch = BudsIcon("M9 11V5a2 2 0 0 1 4 0v6M13 10a2 2 0 0 1 4 0v2M17 11.5a2 2 0 0 1 4 0V15a7 7 0 0 1-7 7h-1.5a6 6 0 0 1-5-2.7L4.6 16a2 2 0 0 1 3.2-2.4L9 15")
    static let more = BudsIcon("M4 7h9M17 7h3M15 5v4M4 17h3M11 17h9M9 15v4")
}

/// Draws a `BudsIcon` in the current foreground style. Decorative: hidden from VoiceOver.
struct Icon: View {
    let icon: BudsIcon
    var size: CGFloat = 24

    init(_ icon: BudsIcon, size: CGFloat = 24) {
        self.icon = icon
        self.size = size
    }

    var body: some View {
        let path = icon.path.applying(CGAffineTransform(scaleX: size / 24, y: size / 24))
        Group {
            if let stroke = icon.stroke {
                path.stroke(style: StrokeStyle(lineWidth: stroke * size / 24, lineCap: .round, lineJoin: .round))
            } else {
                path.fill()
            }
        }
        .frame(width: size, height: size)
        .accessibilityHidden(true)
    }
}

extension Path {
    /// The subset of SVG path data the icons use: M L H V C S A Z, absolute and relative, circular arcs.
    init(svg d: String) {
        self.init()
        var chars = Array(d.unicodeScalars)[...]

        func skipSeparators() { while let c = chars.first, c == " " || c == "," { chars.removeFirst() } }
        func flag() -> Bool { skipSeparators(); return chars.removeFirst() == "1" }
        func number() -> CGFloat {
            skipSeparators()
            var text = "", seenDot = false
            while let c = chars.first {
                if c == "-", !text.isEmpty { break }
                if c == "." { if seenDot { break }; seenDot = true }
                guard c == "-" || c == "." || ("0"..."9").contains(c) else { break }
                text.unicodeScalars.append(c)
                chars.removeFirst()
            }
            return CGFloat(Double(text) ?? 0)
        }

        var at = CGPoint.zero, start = CGPoint.zero, lastControl = CGPoint.zero
        var command: Unicode.Scalar = "M"
        while true {
            skipSeparators()
            guard let next = chars.first else { return }
            if next.properties.isAlphabetic { command = next; chars.removeFirst() }
            let relative = command.properties.isLowercase
            let origin = relative ? at : .zero
            func point() -> CGPoint { let x = number(), y = number(); return CGPoint(x: origin.x + x, y: origin.y + y) }
            var control: CGPoint?

            switch command.properties.uppercaseMapping {
            case "M":
                at = point(); start = at; move(to: at)
                command = relative ? "l" : "L" // further pairs are lines
            case "L": at = point(); addLine(to: at)
            case "H": at.x = origin.x + number(); addLine(to: at)
            case "V": at.y = origin.y + number(); addLine(to: at)
            case "C":
                let c1 = point(), c2 = point()
                at = point(); control = c2
                addCurve(to: at, control1: c1, control2: c2)
            case "S":
                let c1 = CGPoint(x: 2 * at.x - lastControl.x, y: 2 * at.y - lastControl.y), c2 = point()
                at = point(); control = c2
                addCurve(to: at, control1: c1, control2: c2)
            case "A":
                let r = number(); _ = number(); _ = number()
                let large = flag(), sweep = flag(), end = point()
                addCircularArc(from: at, to: end, radius: r, large: large, sweep: sweep)
                at = end
            case "Z": closeSubpath(); at = start
            default: assertionFailure("unsupported path command \(command)"); return
            }
            lastControl = control ?? at
        }
    }

    private mutating func addCircularArc(from a: CGPoint, to b: CGPoint, radius: CGFloat, large: Bool, sweep: Bool) {
        let half = CGPoint(x: (b.x - a.x) / 2, y: (b.y - a.y) / 2)
        let halfChord = hypot(half.x, half.y)
        guard halfChord > 0 else { return }
        let r = max(radius, halfChord)
        let offset = (r * r - halfChord * halfChord).squareRoot() / halfChord * (large == sweep ? -1 : 1)
        let center = CGPoint(x: a.x + half.x - half.y * offset, y: a.y + half.y + half.x * offset)
        addArc(
            center: center, radius: r,
            startAngle: .radians(atan2(a.y - center.y, a.x - center.x)), endAngle: .radians(atan2(b.y - center.y, b.x - center.x)),
            clockwise: !sweep
        )
    }
}
