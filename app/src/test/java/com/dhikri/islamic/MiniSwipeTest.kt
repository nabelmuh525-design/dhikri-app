package com.dhikri.islamic

import com.dhikri.islamic.ui.screens.miniDismissDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class MiniSwipeTest {
    @Test fun physicalDirections() {
        for (sign in listOf(-1,1)) {
            assertEquals(sign,miniDismissDirection(sign*100f,400f,false))
            assertEquals(0,miniDismissDirection(sign*99f,400f,false))
            assertEquals(0,miniDismissDirection(sign*300f,400f,true))
        }
    }
}
