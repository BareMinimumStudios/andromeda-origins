package andromeda.origins.client

import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation

/** Celestial theme shared by the Origin chooser and self-view screens. */
object OriginUiTheme {
    const val PANEL = 0xFF05121F.toInt()
    const val SIDEBAR = 0xFF0C2339.toInt()
    const val BORDER = 0xFF1F4B75.toInt()
    const val DIVIDER = 0xFF284E71.toInt()
    const val TEXT = 0xFFE6EDF6.toInt()
    const val MUTED = 0xFF9FB7D3.toInt()
    const val BODY = TEXT
    const val GOLD = 0xFFFDD541.toInt()
    const val PALE_GOLD = 0xFFF5DC94.toInt()
    const val SCROLL_TRACK = SIDEBAR
    const val SCROLL_THUMB = PALE_GOLD
    private const val BUTTON = 0xFF112B44.toInt()
    private const val BUTTON_HOVER = BORDER
    private const val BUTTON_SELECTED = 0xFF22496D.toInt()
    private const val BUTTON_DISABLED = 0xFF101D2B.toInt()
    private val headingFont = ResourceLocation.parse("andromeda_origins:heading")

    fun heading(text: Component): Component = text.copy().withStyle { it.withFont(headingFont) }
    fun centeredLabel(graphics: GuiGraphics, font: Font, text: Component, left: Int, right: Int, y: Int, color: Int) {
        if (right <= left) return
        val line = font.split(text, right - left).firstOrNull() ?: return
        graphics.drawString(font, line, (left + right - font.width(line)) / 2, y, color, false)
    }

    fun panel(graphics: GuiGraphics, left: Int, top: Int, right: Int, bottom: Int, sidebarRight: Int? = null) {
        graphics.fillGradient(left, top, right, bottom, PANEL, SIDEBAR)
        if (sidebarRight != null) {
            graphics.fill(left + 1, top + 1, sidebarRight, bottom - 1, SIDEBAR)
            graphics.fill(sidebarRight, top + 1, sidebarRight + 1, bottom - 1, DIVIDER)
        }
        graphics.fill(left, top, right, top + 1, BORDER)
        graphics.fill(left, bottom - 1, right, bottom, BORDER)
        graphics.fill(left, top, left + 1, bottom, BORDER)
        graphics.fill(right - 1, top, right, bottom, BORDER)
        for (x in intArrayOf(left + 4, right - 5)) {
            for (y in intArrayOf(top + 4, bottom - 5)) {
                graphics.fill(x - 2, y, x + 3, y + 1, PALE_GOLD)
                graphics.fill(x, y - 2, x + 1, y + 3, PALE_GOLD)
            }
        }
    }

    fun flatButton(graphics: GuiGraphics, font: Font, button: Button?, mouseX: Int, mouseY: Int, selected: Boolean) {
        if (button == null || !button.visible) return
        val x = button.x
        val y = button.y
        val right = x + button.width
        val bottom = y + button.height
        val hovered = mouseX in x until right && mouseY in y until bottom
        val emphasized = button.active && (selected || hovered || button.isFocused)
        val fill = when {
            !button.active -> BUTTON_DISABLED
            selected -> BUTTON_SELECTED
            emphasized -> BUTTON_HOVER
            else -> BUTTON
        }
        val border = if (emphasized) PALE_GOLD else BORDER

        graphics.fill(x, y, right, bottom, fill)
        graphics.fill(x + 1, y, right - 1, y + 1, border)
        graphics.fill(x + 1, bottom - 1, right - 1, bottom, border)
        graphics.fill(x, y + 1, x + 1, bottom - 1, border)
        graphics.fill(right - 1, y + 1, right, bottom - 1, border)
        if (selected) graphics.fill(x + 2, y + 3, x + 3, bottom - 3, GOLD)

        if (button.message.string.isNotEmpty()) {
            val color = if (!button.active) MUTED else if (emphasized) PALE_GOLD else TEXT
            centeredLabel(graphics, font, button.message, x + 4, right - 4, y + (button.height - font.lineHeight) / 2, color)
        }
    }
}
