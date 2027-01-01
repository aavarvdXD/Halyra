package com.aavarvd.halyra.ui

import com.github.weisj.jsvg.parser.SVGLoader
import kotlin.test.Test
import kotlin.test.assertNotNull

class SvgIconTest {
    @Test
    fun newIconCanBeParsed() {
        val url = Thread.currentThread()
            .contextClassLoader
            .getResource("images/new.svg")

        assertNotNull(url)
        assertNotNull(SVGLoader().load(url))
    }
}