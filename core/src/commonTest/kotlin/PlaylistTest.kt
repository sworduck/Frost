import kotlin.test.*
class PlaylistTest {
    @Test fun wrap() {
        val p = Playlist()
        p.step(-1); assertEquals(2,p.index)
        p.step(1); assertEquals(0,p.index)
    }
    @Test fun bagAndBack() {
        val p = Playlist()
        p.random = true
        p.step(1); val second = p.index
        p.step(1); val third = p.index
        assertEquals(3,setOf(0,second,third).size)
        p.step(-1); assertEquals(second,p.index)
        p.step(1); assertEquals(third,p.index)
    }
    @Test fun gestures() {
        touch(0,443.0,1450.0); assertEquals(1,touch(2,443.0,1450.0))
        touch(0,443.5,720.0); assertEquals(1500,touch(2,443.5,720.0))
        touch(0,660.0,1222.0); touch(1,443.0,1450.0)
        assertEquals(100,level()); assertEquals(0,touch(2,443.0,1450.0))
    }

    @Test fun switchThemes() {
        fun tap(y:Int) {
            touch(0,443.0,y.toDouble())
            touch(2,443.0,y.toDouble())
        }
        restoreTheme(-1)
        assertEquals(0,theme())
        val original=track()
        for(i in listOf(1,2,0)) {
            tap(intArrayOf(980,1000,1090)[theme()])
            tap(screenTop()+120)
            assertTrue(inThemes())
            tap(screenTop()+85+rowHeight()*i+40)
            assertEquals(i,theme())
            assertEquals(-1,menu())
            assertEquals(original,track())
            assertTrue(frame(1000,6000,true,false).contains("1/3"))
            assertTrue(frame(1000,6000,true,false).contains("0:01"))
        }
    }
}

