package com.tsc.ascend

import com.tsc.ascend.ui.shell.Tab
import org.junit.Assert.assertEquals
import org.junit.Test

class TabTest {
    @Test
    fun pushTypesOpenTheMatchingTab() {
        assertEquals(Tab.Messages, Tab.forPushType("chat"))
        assertEquals(Tab.Community, Tab.forPushType("group"))
        assertEquals(Tab.Home, Tab.forPushType(""))
        assertEquals(Tab.Home, Tab.forPushType(null))
    }

    @Test
    fun tabsKeepTheFlutterOrder() {
        assertEquals(
            listOf("Home", "Messages", "Create", "Community", "Profile"),
            Tab.entries.map { it.name },
        )
    }
}
