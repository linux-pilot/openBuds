import SwiftUI

/// A sticker-style earbud: white body, ink outline, coloured ear tip. Drawn on an 80×150 grid and
/// scaled to fit; `mirrored` gives the right bud.
struct BudSticker: View {
    var mirrored = false
    var tilt: Double = -12
    var tip: Color
    var outline: CGFloat = 3
    @Environment(\.palette) private var c

    var body: some View {
        Canvas { context, size in
            let k = min(size.width / 80, size.height / 150)
            context.translateBy(x: (size.width - 80 * k) / 2, y: (size.height - 150 * k) / 2)
            context.scaleBy(x: k, y: k)
            func draw(_ path: Path, _ color: Color) {
                context.fill(path, with: .color(color))
                context.stroke(path, with: .color(c.ink), lineWidth: outline)
            }
            func rect(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat, _ r: CGFloat) -> Path {
                Path(roundedRect: CGRect(x: x, y: y, width: w, height: h), cornerRadius: r, style: .circular)
            }
            func oval(_ cx: CGFloat, _ cy: CGFloat, _ rx: CGFloat, _ ry: CGFloat) -> Path {
                Path(ellipseIn: CGRect(x: cx - rx, y: cy - ry, width: 2 * rx, height: 2 * ry))
            }
            draw(rect(30, 52, 24, 88, 12), c.budFill)
            draw(rect(36, 112, 12, 18, 6), c.lime)
            draw(oval(40, 44, 32, 30), c.budFill)
            draw(oval(20, 38, 13, 15), tip)
        }
        .scaleEffect(x: mirrored ? -1 : 1)
        .rotationEffect(.degrees(mirrored ? -tilt : tilt))
        .accessibilityHidden(true)
    }
}

/// A four-point sparkle with an ink outline.
struct Sparkle: View {
    let color: Color
    @Environment(\.palette) private var c

    var body: some View {
        Canvas { context, size in
            let side = min(size.width, size.height), m = side / 2, r = m * 0.9
            let center = CGPoint(x: m, y: m)
            var p = Path()
            p.move(to: CGPoint(x: m, y: m - r))
            p.addQuadCurve(to: CGPoint(x: m + r, y: m), control: center)
            p.addQuadCurve(to: CGPoint(x: m, y: m + r), control: center)
            p.addQuadCurve(to: CGPoint(x: m - r, y: m), control: center)
            p.addQuadCurve(to: CGPoint(x: m, y: m - r), control: center)
            p.closeSubpath()
            context.fill(p, with: .color(color))
            context.stroke(p, with: .color(c.ink), style: StrokeStyle(lineWidth: side * 0.07, miterLimit: 4))
        }
        .accessibilityHidden(true)
    }
}

/// Material's "cookie": a star whose corners are rounded until the edges disappear.
struct Cookie: Shape {
    let sides: Int
    let innerRadius: CGFloat
    /// The bounds Material scales the shape by. They enclose its curves' control points, so they are
    /// a little larger than the outline itself.
    let box: CGRect

    static let seven = Cookie(sides: 7, innerRadius: 0.75, box: CGRect(x: -0.8941, y: -0.8593, width: 1.7883, height: 1.7102))
    static let nine = Cookie(sides: 9, innerRadius: 0.8, box: CGRect(x: -0.9260, y: -0.9017, width: 1.8521, height: 1.7997))
    static let twelve = Cookie(sides: 12, innerRadius: 0.8, box: CGRect(x: -0.9335, y: -0.9143, width: 1.8670, height: 1.8478))

    func path(in rect: CGRect) -> Path {
        let count = sides * 2
        let points = (0..<count).map { i -> CGPoint in
            let angle = CGFloat(i) * .pi / CGFloat(sides) - .pi / 2
            let r = i.isMultiple(of: 2) ? 1 : innerRadius
            return CGPoint(x: r * cos(angle), y: r * sin(angle))
        }
        // Each corner wants radius 0.5; where two neighbours don't fit on their shared edge, both shrink.
        let cornerRadius: CGFloat = 0.5
        let edge = hypot(points[1].x - points[0].x, points[1].y - points[0].y)
        func cut(_ i: Int) -> CGFloat {
            let p = points[i], a = points[(i + count - 1) % count], b = points[(i + 1) % count]
            let cosine = ((a.x - p.x) * (b.x - p.x) + (a.y - p.y) * (b.y - p.y)) / (edge * edge)
            return cornerRadius * (cosine + 1) / (1 - cosine * cosine).squareRoot()
        }
        let outerCut = cut(0)
        let ratio = min(1, edge / (outerCut + cut(1)))
        let t = outerCut * ratio / edge, last = points[count - 1]

        var path = Path()
        path.move(to: CGPoint(x: points[0].x + (last.x - points[0].x) * t, y: points[0].y + (last.y - points[0].y) * t))
        for i in 0..<count {
            path.addArc(tangent1End: points[i], tangent2End: points[(i + 1) % count], radius: cornerRadius * ratio)
        }
        path.closeSubpath()

        let scale = min(rect.width, rect.height) / max(box.width, box.height)
        return path.applying(
            CGAffineTransform(translationX: rect.midX, y: rect.midY).scaledBy(x: scale, y: scale).translatedBy(x: -box.midX, y: -box.midY)
        )
    }
}

/// A cookie, filled and slowly turning. Stays still when the system asks for reduced motion.
struct SpinningCookie: View {
    let shape: Cookie
    let color: Color
    let period: Double
    @State private var turning = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        shape.fill(color)
            .rotationEffect(.degrees(turning ? 360 : 0))
            .animation(turning ? .linear(duration: period).repeatForever(autoreverses: false) : nil, value: turning)
            .onAppear { turning = !reduceMotion }
            .accessibilityHidden(true)
    }
}

/// Material's indeterminate wavy progress line: two wave segments racing along a flat track.
struct WavyProgress: View {
    let color: Color
    let track: Color

    private static let stroke: CGFloat = 4, gap: CGFloat = 4, wavelength: CGFloat = 20
    private static let easing = UnitCurve.bezier(startControlPoint: UnitPoint(x: 0.3, y: 0), endControlPoint: UnitPoint(x: 0.8, y: 0.15))

    var body: some View {
        TimelineView(.animation) { timeline in
            Canvas { context, size in draw(context, size, at: timeline.date.timeIntervalSinceReferenceDate) }
        }
        .frame(height: 10)
        .accessibilityElement()
        .accessibilityLabel("Connecting")
    }

    private func draw(_ context: GraphicsContext, _ size: CGSize, at time: Double) {
        let ms = time.truncatingRemainder(dividingBy: 1.75) * 1000
        func progress(delay: Double, duration: Double) -> CGFloat { Self.easing.value(at: min(max((ms - delay) / duration, 0), 1)) }
        let segments = [
            (tail: progress(delay: 250, duration: 1000), head: progress(delay: 0, duration: 1000)),
            (tail: progress(delay: 900, duration: 850), head: progress(delay: 650, duration: 850)),
        ]
        let cap = Self.stroke / 2, mid = size.height / 2
        let style = StrokeStyle(lineWidth: Self.stroke, lineCap: .round)
        let shift = time.truncatingRemainder(dividingBy: 1) * Self.wavelength
        func clamp(_ x: CGFloat) -> CGFloat { min(max(x, cap), size.width - cap) }

        // The track fills whatever the wave segments leave free, right to left.
        var trackPath = Path(), trackEnd = size.width - cap
        func addTrack(from x: CGFloat) {
            guard trackEnd > x else { return }
            trackPath.move(to: CGPoint(x: trackEnd, y: mid))
            trackPath.addLine(to: CGPoint(x: x, y: mid))
        }
        let firstHead = segments[0].head * size.width
        let visible = firstHead >= cap
        let spacing = visible ? min(firstHead - cap, Self.gap) + cap * 2 : 0
        for segment in segments {
            let head = clamp(segment.head * size.width), tail = clamp(segment.tail * size.width)
            addTrack(from: max(cap, head + spacing))
            guard segment.head > segment.tail else { continue }
            trackEnd = max(cap, tail - spacing)

            var wave = Path()
            wave.move(to: CGPoint(x: tail, y: waveY(tail + shift, mid)))
            for x in stride(from: tail, to: head, by: 0.5) { wave.addLine(to: CGPoint(x: x, y: waveY(x + shift, mid))) }
            wave.addLine(to: CGPoint(x: head, y: waveY(head + shift, mid)))
            context.stroke(wave, with: .color(color), style: style)
        }
        addTrack(from: cap)
        context.stroke(trackPath, with: .color(track), style: style)
    }

    /// Alternating parabolic arcs, 3 pt high, half a wavelength each.
    private func waveY(_ x: CGFloat, _ mid: CGFloat) -> CGFloat {
        let half = Self.wavelength / 2, n = floor(x / half), t = x / half - n
        return mid + 12 * t * (1 - t) * (n.truncatingRemainder(dividingBy: 2) == 0 ? 1 : -1)
    }
}
