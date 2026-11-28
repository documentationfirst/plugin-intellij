package ai.documentationfirst.ddd.toolwindow

import ai.documentationfirst.ddd.integration.rootDocumentLinks
import com.intellij.ui.JBColor
import com.intellij.util.ui.JBUI
import java.awt.Cursor
import java.awt.Color
import java.awt.Dimension
import java.awt.GridLayout
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.io.File
import javax.swing.JButton
import javax.swing.JPanel
import javax.swing.SwingConstants
import javax.swing.UIManager

/** Non-scrolling links below the tree. Rows wrap as the tool window narrows. */
class RootDocumentsPanel(private val openFile: (File) -> Unit) : JPanel(GridLayout(0, 4, JBUI.scale(8), JBUI.scale(2))) {
    init {
        border = JBUI.Borders.empty(4, 12)
        minimumSize = Dimension(0, 0)
        addComponentListener(object : ComponentAdapter() {
            override fun componentResized(e: ComponentEvent) { updateColumns() }
        })
    }

    fun load(root: File) {
        removeAll()
        for (link in rootDocumentLinks(root)) {
            val file = link.file ?: continue
            add(JButton(link.label).apply {
                name = file.name
                horizontalAlignment = SwingConstants.LEFT
                font = UIManager.getFont("Label.font")
                foreground = JBColor(Color(140, 82, 200), Color(190, 145, 235))
                cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                isContentAreaFilled = false
                isBorderPainted = false
                border = JBUI.Borders.empty(4, 0)
                toolTipText = file.absolutePath
                accessibleContext.accessibleDescription = file.absolutePath
                addActionListener { if (file.isFile) openFile(file) }
            })
        }
        isVisible = componentCount > 0
        updateColumns()
        revalidate()
        repaint()
    }

    private fun updateColumns() {
        if (componentCount == 0) return
        val grid = layout as GridLayout
        val largest = components.maxOf { it.preferredSize.width }
        val available = (width - insets.left - insets.right).coerceAtLeast(1)
        val columns = ((available + grid.hgap) / (largest + grid.hgap).coerceAtLeast(1)).coerceIn(1, componentCount)
        if (grid.columns != columns) { grid.columns = columns; revalidate() }
        minimumSize = Dimension(0, preferredSize.height)
    }
}
