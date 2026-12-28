package com.dhikri.islamic

import com.dhikri.islamic.data.local.entity.AyahEntity
import com.dhikri.islamic.domain.util.RuqyahPlan as Plan
import org.junit.Assert.*
import org.junit.Test

class RuqyahPlanTest {
    private fun lines(s:Int,n:Int,start:Int=1)=(start until start+n).map {
        AyahEntity(it,s,it,"","","",1,1,1,1,0,null)
    }
    private val f=lines(1,7)
    private val k=lines(2,1,255)
    private val m=lines(112,4)+lines(113,5)+lines(114,6)

    @Test fun completeSurahsBeforeNextRound() {
        assertEquals(listOf(4,5,6),Plan.parts.map{it.split(" ۝ ").size})
        assertTrue(Plan.parts.all{it.startsWith("﴿") && it.endsWith("﴾")})
        assertEquals(9,Plan.target(Plan.THREE,false))
        assertEquals(m+m+m,Plan.playlist(3,false,f,k,m))
        assertEquals(f+k+m+m+m,Plan.playlist(0,false,f,k,m))
    }
    @Test fun sevenIsOptionalAndRepeatsWholeFatiha() {
        assertEquals(1,Plan.target(0,false))
        assertEquals(7,Plan.target(0,true))
        assertEquals(List(7){f}.flatten(),Plan.playlist(1,true,f,k,m))
        assertEquals(k,Plan.playlist(2,true,f,k,m))
    }
    @Test fun painPrayerOrderAndCounts() {
        val pain=Plan.items.takeLast(2)
        assertEquals(listOf(3,7),pain.map{it.repeatCount})
        assertTrue(pain.all{"2202" in it.source})
        assertFalse("ضع يدك" in pain[0].text)
        assertTrue("ضع يدك" in pain[0].instruction)
    }
    @Test fun skipCompletedAndWrapToFirstUnfinished() {
        val counts=IntArray(Plan.items.size){Plan.target(it,false)}
        assertEquals(-1,Plan.next(counts,false))
        counts[2]=8
        assertEquals(2,Plan.next(counts,false,6))
        assertEquals(0,Plan.next(counts,true))
    }
}
