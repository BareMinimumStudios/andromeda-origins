package andromeda.origins.client

import com.mojang.blaze3d.systems.RenderSystem
import dev.overgrown.apoli.client.IconRenderer
import dev.overgrown.apoli.power.ApoliPowers
import dev.overgrown.apoli.power.Power
import dev.overgrown.origins.badge.Badge
import dev.overgrown.origins.badge.CraftingRecipeBadge
import dev.overgrown.origins.client.BadgeClientState
import dev.overgrown.origins.origin.Origin
import kotlin.math.max
import kotlin.math.min
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FormattedText
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.player.Player


/**
 * Shared rich-text Origin document renderer used by both the chooser and the O-key self viewer.
 *
 *
 * This class deliberately owns only presentation. Origin state, power visibility, selection,
 * networking, scrolling input and layer flow remain owned by Overgrown's screens/mixins.
 */
object OriginRichReaderRenderer {
    private const val LINE_HEIGHT: Int = 12

     /** Renders the current Origin document and returns the maximum valid scroll offset.  */
    fun render(graphics: GuiGraphics, font: Font, origin: Origin?, viewer: Player?,
    bounds: OriginRichReaderRenderer.Bounds, scrollPos: Int, mouseX: Int, mouseY: Int, partialTick: Float): Int {
        if (origin == null || bounds.width() < 60 || bounds.height() < 48) return 0

        val left: Int = bounds.left
        val top: Int = bounds.top
        val right: Int = bounds.right
        val bottom: Int = bounds.bottom

        val headerY: Int = top + 5
        IconRenderer.render(graphics, origin.icon(), left + 13, headerY + 1)
        val originName = OriginUiTheme.heading(origin.name())
        val nameX = left + 37
        val impactName = Component.translatable("origins.gui.impact." + origin.impact().name.lowercase())
        val impact = Component.translatable("andromeda_origins.screen.reader.impact", impactName)
        val impactWidth = font.width(impact)
        val headerRight = right - 13
        val sameLine = nameX + font.width(originName) + 8 + impactWidth <= headerRight
        val nameLines = if (bounds.height() >= 66) 2 else 1
        val names = font.split(originName, headerRight - nameX).take(nameLines)
        for ((index, line) in names.withIndex()) {
            graphics.drawString(font, line, nameX, headerY + 1 + index * LINE_HEIGHT, OriginUiTheme.PALE_GOLD, false)
        }
        val impactY = headerY + 1 + if (sameLine) 0 else names.size * LINE_HEIGHT
        val impactLine = font.split(impact, headerRight - nameX).firstOrNull()
        if (impactLine != null) {
            graphics.drawString(font, impactLine, headerRight - font.width(impactLine), impactY, OriginUiTheme.MUTED, false)
        }
        val dividerY = max(headerY + 20, impactY + LINE_HEIGHT)
        graphics.fill(left + 12, dividerY, right - 12, dividerY + 1, OriginUiTheme.DIVIDER)

        val contentLeft = left + 15
        val contentRight = right - 16
        val contentTop = dividerY + 8
        val contentBottom = bottom - 8
        val textWidth = contentRight - contentLeft - 4
        if (textWidth < 12 || contentBottom <= contentTop) return 0
        val visibleLines = contentTop..(contentBottom - font.lineHeight)
        var y: Int = contentTop - scrollPos
        var hoveredBadge: Badge? = null
        var hoveredBadgePowerId: ResourceLocation? = null

        graphics.enableScissor(contentLeft - 2, contentTop, contentRight + 2, contentBottom)

        y = OriginRichReaderRenderer.drawSection(graphics, font, Component.translatable("andromeda_origins.screen.reader.overview"), y, contentLeft, textWidth, visibleLines)
        y = OriginRichReaderRenderer.drawWrapped(graphics, font, origin.description(), y, contentLeft + 2,
        textWidth - 4, OriginUiTheme.BODY, OriginRichReaderRenderer.LINE_HEIGHT, visibleLines)
        y += 10

        y = OriginRichReaderRenderer.drawSection(graphics, font, Component.translatable("andromeda_origins.screen.reader.powers_traits"), y, contentLeft, textWidth, visibleLines)
        val shownPowers: MutableList<ResourceLocation> = if (viewer != null) origin.powersFor(viewer) else origin.powers()
        for (powerId in shownPowers) {
            val power: Power? = ApoliPowers.get(powerId)
            if (power == null || power.hidden()) continue

            val powerName = Component.literal("• ").append(power.displayName(powerId)).withStyle(ChatFormatting.BOLD)
            y = OriginRichReaderRenderer.drawWrapped(graphics, font, powerName, y, contentLeft, textWidth,
            OriginUiTheme.PALE_GOLD, OriginRichReaderRenderer.LINE_HEIGHT, visibleLines)

            val badges: MutableList<Badge> = BadgeClientState.get(powerId)
            if (!badges.isEmpty()) {
                val row: BadgeRow = OriginRichReaderRenderer.drawBadges(graphics, badges, powerId, contentLeft + 7, contentLeft + textWidth,
                y, mouseX, mouseY, contentTop, contentBottom)
                y = row.nextY
                if (row.hovered != null) {
                    hoveredBadge = row.hovered
                    hoveredBadgePowerId = row.powerId
                }
            } else {
                y += 2
            }

            y = OriginRichReaderRenderer.drawWrapped(graphics, font, power.displayDescription(powerId), y,
            contentLeft + 7, textWidth - 7, OriginUiTheme.BODY, OriginRichReaderRenderer.LINE_HEIGHT, visibleLines)
            y += 9
        }

        graphics.disableScissor()

        val fullHeight: Int = (y + scrollPos) - contentTop
        val viewport: Int = max(1, contentBottom - contentTop)
        val maxScroll: Int = max(0, fullHeight - viewport)
        OriginRichReaderRenderer.renderScrollbar(graphics, right, contentTop, contentBottom, scrollPos, maxScroll, fullHeight, viewport)

        if (hoveredBadge != null && hoveredBadge.hasTooltip()) {
            val widthLimit = min(240, max(60, Minecraft.getInstance().window.guiScaledWidth - 24))
            RenderSystem.enableBlend()
            RenderSystem.defaultBlendFunc()
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
            if (hoveredBadge is CraftingRecipeBadge) {
                RecipeBadgeTooltip.render(graphics, font, hoveredBadge, mouseX, mouseY, widthLimit)
            } else {
                hoveredBadge.renderTooltip(graphics, font, mouseX, mouseY, widthLimit, hoveredBadgePowerId, partialTick)
            }
        }
        return maxScroll
    }

    private fun drawBadges(graphics: GuiGraphics, badges: MutableList<Badge>, powerId: ResourceLocation,
    startX: Int, right: Int, y: Int, mouseX: Int, mouseY: Int,
    clipTop: Int, clipBottom: Int): BadgeRow {
        val size: Int = 9
        val step: Int = 11
        var x: Int = startX
        var rowY: Int = y
        var hovered: Badge? = null

        for (badge in badges) {
            if (x + size > right) {
                x = startX
                rowY += step
            }
            if (rowY >= clipTop && rowY + size <= clipBottom) {
                val sprite: ResourceLocation = OriginRichReaderRenderer.resolveBadgeSprite(badge)
                val spriteSize: Int = OriginRichReaderRenderer.badgeSpriteSize(sprite)
                RenderSystem.enableBlend()
                RenderSystem.defaultBlendFunc()
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f)
                graphics.blit(sprite, x, rowY, size, size,
                0.0f, 0.0f, spriteSize, spriteSize, spriteSize, spriteSize)
                if (badge.hasTooltip() && mouseX >= x && mouseX < x + size && mouseY >= max(rowY, clipTop) && mouseY < min(rowY + size, clipBottom)) {
                    hovered = badge
                }
            }
            x += step
        }
        return BadgeRow(rowY + step + 1, hovered, if (hovered == null) null else powerId)
    }

    private fun resolveBadgeSprite(badge: Badge): ResourceLocation {
        val minecraft: Minecraft = Minecraft.getInstance()
        val requested = badge.spriteId()
        if (minecraft.getResourceManager().getResource(requested).isPresent()) return requested
        for (fallback in badge.fallback()) {
            if (minecraft.getResourceManager().getResource(fallback).isPresent()) return fallback
        }

        // Native badge artwork stays in its dependency. Missing resources use our own
        // informational glyph while retaining the badge's full tooltip and behavior.
        return ResourceLocation.fromNamespaceAndPath(
            "andromeda_origins", "textures/gui/badge/fallback.png")
    }

    private fun badgeSpriteSize(sprite: ResourceLocation?): Int {
        // BadgeClientState caches dimensions by id, and works for both Origins' sprite namespace
        // and our independently drawn fallback glyph.
        return BadgeClientState.spriteSize(sprite)
    }

    private fun drawSection(graphics: GuiGraphics, font: Font, label: Component, y: Int, x: Int, width: Int, visibleLines: IntRange): Int {
        val heading = label.copy().withStyle(ChatFormatting.BOLD)
        val lines = font.split(heading, width)
        if (lines.isEmpty()) return y
        for ((index, line) in lines.withIndex()) {
            val lineY = y + index * LINE_HEIGHT
            if (lineY in visibleLines) graphics.drawString(font, line, x, lineY, OriginUiTheme.PALE_GOLD, false)
        }
        val lineX = x + font.width(lines.last()) + 7
        val lineY = y + (lines.size - 1) * LINE_HEIGHT + 5
        if (lineX < x + width && lineY - 5 in visibleLines) {
            graphics.fill(lineX, lineY, x + width, lineY + 1, OriginUiTheme.DIVIDER)
        }
        return y + (lines.size - 1) * LINE_HEIGHT + 15
    }

    private fun drawWrapped(graphics: GuiGraphics, font: Font, component: FormattedText, y: Int, x: Int,
    width: Int, fallbackColor: Int, lineHeight: Int, visibleLines: IntRange): Int {
        var y: Int = y
        for (line in font.split(component, max(1, width))) {
            if (y in visibleLines) graphics.drawString(font, line, x, y, fallbackColor, false)
            y += lineHeight
        }
        return y
    }

    private fun renderScrollbar(graphics: GuiGraphics, right: Int, trackTop: Int, trackBottom: Int,
    scrollPos: Int, maxScroll: Int, fullHeight: Int, viewport: Int) {
        if (maxScroll <= 0) return
        val trackX: Int = right - 8
        graphics.fill(trackX, trackTop, trackX + 3, trackBottom, OriginUiTheme.SCROLL_TRACK)
        val trackHeight: Int = trackBottom - trackTop
        val thumbHeight: Int = max(min(18, trackHeight),
        ((viewport / max(viewport, fullHeight).toFloat()) * trackHeight).toInt())
        val travel = trackHeight - thumbHeight
        val thumbY: Int = trackTop + ((scrollPos.coerceIn(0, maxScroll) / maxScroll.toFloat()) * travel).toInt()
        graphics.fill(trackX - 1, thumbY, trackX + 4, thumbY + thumbHeight, OriginUiTheme.SCROLL_THUMB)
    }

    data class Bounds (val left: Int, val top: Int, val right: Int, val bottom: Int) {
        fun width(): Int {
            return max(0, right - left)
        }

        fun height(): Int {
            return max(0, bottom - top)
        }
    }


    private data class BadgeRow (val nextY: Int, val hovered: Badge?, val powerId: ResourceLocation?) {
    }

}
