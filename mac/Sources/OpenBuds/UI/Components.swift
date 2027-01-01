import SwiftUI

/// A tappable surface: Material's hover and press tints, clipped to `shape`.
struct SurfaceButtonStyle<S: Shape>: ButtonStyle {
    let shape: S

    func makeBody(configuration: Configuration) -> some View { Tinted(shape: shape, configuration: configuration) }

    private struct Tinted: View {
        let shape: S
        let configuration: Configuration
        @State private var hovering = false

        var body: some View {
            configuration.label
                .overlay { shape.fill(.foreground).opacity(configuration.isPressed ? 0.12 : hovering ? 0.06 : 0).allowsHitTesting(false) }
                .contentShape(shape)
                .onHover { hovering = $0 }
        }
    }
}

extension View {
    /// Fill, content colour and tap target for one coloured surface.
    func surface<S: InsettableShape>(_ shape: S, _ fill: Color, _ content: Color, border: Color = .clear, borderWidth: CGFloat = 2.5) -> some View {
        background { shape.fill(fill).strokeBorder(border, lineWidth: borderWidth) }.foregroundStyle(content)
    }
}

/// A selectable surface whose corners spring between a round idle shape and a squarer selected one.
struct MorphingButton<Label: View>: View {
    let selected: Bool
    var radius: (selected: CGFloat, idle: CGFloat) = (28, 46)
    let fill: Color
    let content: Color
    var border: Color = .clear
    let action: () -> Void
    @ViewBuilder let label: Label

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: selected ? radius.selected : radius.idle, style: .circular)
        Button(action: action) {
            label
                .foregroundStyle(content)
                .background { shape.fill(fill).strokeBorder(border, lineWidth: 2.5).animation(.fastSpatial, value: selected) }
        }
        .buttonStyle(SurfaceButtonStyle(shape: shape))
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

struct IconBadge<S: Shape>: View {
    let icon: BudsIcon
    let background: Color
    let tint: Color
    let shape: S
    var size: CGFloat = 44
    var iconSize: CGFloat = 22

    var body: some View {
        Icon(icon, size: iconSize)
            .foregroundStyle(tint)
            .frame(width: size, height: size)
            .background(background, in: shape)
    }
}

struct SectionHeader: View {
    let text: String
    var trailing: String?
    @Environment(\.palette) private var c

    var body: some View {
        HStack(alignment: .bottom, spacing: 0) {
            Text(text).type(.headlineSmall).foregroundStyle(c.onSurface).accessibilityAddTraits(.isHeader)
            Spacer(minLength: 0)
            if let trailing { Text(trailing).type(.labelSmall).foregroundStyle(c.onSurfaceVariant) }
        }
        .padding(.horizontal, 4)
    }
}

struct Pill: View {
    let text: String
    let background: Color
    let content: Color

    var body: some View {
        Text(text).type(.labelSmall.weight(700)).foregroundStyle(content)
            .padding(.horizontal, 12).padding(.vertical, 6)
            .background(background, in: Capsule(style: .circular))
    }
}

struct ToggleItem: Identifiable {
    let feature: Feature
    let icon: BudsIcon
    let tint: Color
    let onTint: Color
    let badge: AnyShape
    let title: String
    let description: String
    var id: Feature { feature }
}

/// A stack of switch rows that reads as one rounded group.
struct ToggleGroup: View {
    let model: BudsModel
    let items: [ToggleItem]
    @Environment(\.palette) private var c

    var body: some View {
        VStack(spacing: 4) {
            ForEach(Array(items.enumerated()), id: \.element.id) { i, item in
                Toggle(isOn: Binding { model.state.isOn(item.feature) } set: { model.setSwitch(item.feature, $0) }) {
                    HStack(spacing: 14) {
                        IconBadge(icon: item.icon, background: item.tint, tint: item.onTint, shape: item.badge, size: 40, iconSize: 20)
                        VStack(alignment: .leading, spacing: 1) {
                            Text(item.title).type(.titleSmall)
                            Text(item.description).type(.bodySmall).foregroundStyle(c.onSurfaceVariant)
                        }
                        Spacer(minLength: 8)
                    }
                }
                .toggleStyle(.switch)
                .tint(c.primary)
                .accessibilityLabel(item.title)
                .padding(.leading, 12).padding(.trailing, 16).padding(.vertical, 11)
                .surface(groupCorners(i, of: items.count), c.surfaceContainer, c.onSurface)
            }
        }
    }
}

/// Lays children out left to right, wrapping like text.
struct FlowLayout: Layout {
    var spacing: CGFloat = 6

    private func rows(_ width: CGFloat, _ subviews: Subviews) -> [(range: Range<Int>, height: CGFloat)] {
        var rows: [(range: Range<Int>, height: CGFloat)] = []
        var start = 0, x: CGFloat = 0, height: CGFloat = 0
        for i in subviews.indices {
            let size = subviews[i].sizeThatFits(.unspecified)
            if i > start, x + size.width > width {
                rows.append((start..<i, height))
                (start, x, height) = (i, 0, 0)
            }
            x += size.width + spacing
            height = max(height, size.height)
        }
        if start < subviews.count { rows.append((start..<subviews.count, height)) }
        return rows
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.width ?? .infinity
        let rows = rows(width, subviews)
        let height = rows.map(\.height).reduce(0, +) + spacing * CGFloat(max(rows.count - 1, 0))
        let used = rows.map { row in row.range.map { subviews[$0].sizeThatFits(.unspecified).width }.reduce(-spacing) { $0 + $1 + spacing } }.max() ?? 0
        return CGSize(width: width.isFinite ? width : used, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var y = bounds.minY
        for row in rows(bounds.width, subviews) {
            var x = bounds.minX
            for i in row.range {
                subviews[i].place(at: CGPoint(x: x, y: y), proposal: .unspecified)
                x += subviews[i].sizeThatFits(.unspecified).width + spacing
            }
            y += row.height + spacing
        }
    }
}

/// A page that fills the window when there is room and scrolls when there isn't.
struct FillingScroll<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        GeometryReader { geometry in
            ScrollView {
                content.frame(maxWidth: .infinity, minHeight: geometry.size.height)
            }
            .scrollBounceBehavior(.basedOnSize)
        }
    }
}
