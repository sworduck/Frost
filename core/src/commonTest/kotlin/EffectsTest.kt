import kotlin.test.*

class EffectsTest {
    @Test fun physicalFeedback() {
        restoreTheme(0)
        feedback(0,443.0,1222.0,1000)
        assertTrue(shouldClick(1000,false))
        assertFalse(shouldClick(1010,true))
        val held=effects(1100).split(" ")
        assertEquals("100",held[4])
        assertEquals(5+35*4,held.size)
        feedback(2,443.0,1222.0,1150)
        assertEquals("0",effects(1400).split(" ")[4])
        assertNotEquals(held.drop(5),effects(1400).split(" ").drop(5))
        setClicks(false)
        assertFalse(shouldClick(1500,true))
        setClicks(true)
    }
}
