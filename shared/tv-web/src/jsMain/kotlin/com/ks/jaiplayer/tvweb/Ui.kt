package com.ks.jaiplayer.tvweb

import kotlinx.browser.document
import org.w3c.dom.Element
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLInputElement

fun element(tag: String, classes: String = "", text: String? = null, parent: Element? = null): HTMLElement {
    val node = document.createElement(tag) as HTMLElement
    if (classes.isNotEmpty()) node.className = classes
    if (text != null) node.textContent = text
    parent?.appendChild(node)
    return node
}

fun Element.clear() {
    while (firstChild != null) removeChild(firstChild!!)
}

fun button(text: String, classes: String = ""): HTMLElement = element("div", "item $classes", text)

/**
 * The things the remote can focus, in rows. One [Focus] says which has it; a pointer (LG's Magic
 * Remote, a mouse) moves the same focus.
 */
class FocusRows {
    private val rows = mutableListOf<List<Pair<HTMLElement, () -> Unit>>>()
    var focus = Focus()
        private set

    fun clear() = rows.clear()

    fun add(parent: Element, items: List<Pair<HTMLElement, () -> Unit>>) {
        if (items.isEmpty()) return
        val row = element("div", "row", parent = parent)
        val r = rows.size
        items.forEachIndexed { c, (node, action) ->
            row.appendChild(node)
            node.addEventListener("mouseover", { show(Focus(r, c)) })
            node.addEventListener("click", { action() })
        }
        rows += items
    }

    private fun sizes() = rows.map { it.size }
    private val current get() = rows.getOrNull(focus.row)?.getOrNull(focus.column)

    fun show(target: Focus = focus) {
        current?.first?.let {
            it.classList.remove("focus")
            if (it is HTMLInputElement) it.blur()
        }
        focus = target.within(sizes())
        val node = current?.first ?: return
        node.classList.add("focus")
        reveal(node)
    }

    fun move(key: RemoteKey) = show(focus.move(key, sizes()))

    fun activate() {
        val (node, action) = current ?: return
        // OK in a text field opens the TV's keyboard.
        if (node is HTMLInputElement) node.focus() else action()
    }

    /** Scrolls the list so the focused row is on screen. */
    private fun reveal(node: HTMLElement) {
        var list: Element? = node.parentElement
        while (list != null && !list.classList.contains("list") && !list.classList.contains("menu")) list = list.parentElement
        val box = list as? HTMLElement ?: return
        val inner = node.getBoundingClientRect()
        val outer = box.getBoundingClientRect()
        if (inner.bottom > outer.bottom) box.scrollTop += inner.bottom - outer.bottom + 8
        if (inner.top < outer.top) box.scrollTop -= outer.top - inner.top + 8
    }
}
