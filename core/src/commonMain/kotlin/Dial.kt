import kotlin.math.*

class Playlist {
    val songs = mutableListOf("Первый снег", "Лёд и звёзды", "В полночь")
    var index = 0
    var random = false
    private val bag = mutableListOf<Int>()
    private val history = mutableListOf<Int>()
    fun select(i: Int) {
        index = i
        history.clear()
        bag.clear()
    }
    fun step(direction: Int) {
        if (!random) {
            index = (index + direction).mod(songs.size)
        } else if (direction < 0 && history.isNotEmpty()) {
            bag.add(index)
            index = history.removeAt(history.lastIndex)
        } else {
            if (bag.isEmpty()) bag.addAll(songs.indices.filter { it != index }.shuffled())
            if (history.size >= 100) history.removeAt(0)
            history.add(index)
            index = bag.removeAt(bag.lastIndex)
        }
    }
}

private val list = Playlist()
private var cursor = -1
private var volume = 75
private var angle = 0.0
private var residue = 0.0
private var dragging = false
private var region = 0
private var x0 = 0.0
private var y0 = 0.0
fun track() = list.index
fun level() = volume
fun menu() = cursor
fun shuffle() = list.random
fun count() = list.songs.size
fun title(i: Int) = list.songs[i]
fun appendSong(name: String) { list.songs.add(name.replace('\n',' ').replace('\t',' ').replace('\r',' ').take(200)) }
fun selectSong(i: Int) { list.select(i); cursor = -1 }
fun setLevel(v: Int) { volume = v.coerceIn(0,100) }

private val skins = listOf("Polar Mini","Ruby Classic","Taiga Nocturne")
private var skin = 0
private var themePicker = false
private var repeatOne = false
fun theme() = skin
fun restoreTheme(id: Int) { skin = if (id in skins.indices) id else 0 }
fun nextSong() { if (!repeatOne) list.step(1) }
fun back() {
    cursor = if (themePicker) 0 else -1
    themePicker = false
}
private fun length() = if (themePicker) 3 else count()+5
internal fun row(i: Int): String = if (themePicker) {
    (if (i==skin) "•  " else "    ") + skins[i]
} else when (i) {
    0 -> "Тема   ›   " + skins[skin]
    1 -> "Добавить музыку…"
    2 -> "Вперемешку   " + if (shuffle()) "вкл" else "выкл"
    3 -> "Повтор   " + if (repeatOne) "трека" else "всех"
    4 -> "Щелчки   " + if (clicks()) "вкл" else "выкл"
    else -> (if (track()==i-5) "•  " else "") + title(i-5)
}
internal fun rows() = length()
internal fun inThemes() = themePicker
internal fun firstRow() = (cursor - 2).coerceIn(0, max(0,length()-5))
private fun choose(): Int {
    if (themePicker) {
        skin = cursor
        themePicker = false
        cursor = -1
        return 5
    }
    when (cursor) {
        -1 -> cursor = track()+5
        0 -> { themePicker = true; cursor = skin }
        1 -> { cursor = -1; return 4 }
        2 -> { list.random = !shuffle(); list.select(track()) }
        3 -> repeatOne = !repeatOne
        4 -> { setClicks(!clicks()); return 6 }
        else -> { selectSong(cursor-5); return 2 }
    }
    return 0
}

// Coordinates use the artwork's 887 x 1774 grid. Phases: down, move, up.
// Actions: 1 toggle, 2 load, 3 gain, 4 picker, 5 save skin, 6 save clicks, 1000..2000 seek.
fun touch(phase: Int, x: Double, y: Double): Int {
    val dx = x-443
    val dy = y-wheelY()
    val a = atan2(dy,dx)
    val r = hypot(dx,dy)
    val top = screenTop()
    val bottom = screenBottom()
    if (phase == 0) {
        x0 = x; y0 = y; angle = a; residue = 0.0; dragging = false
        region = when {
            r < 126 -> 1
            r <= 338 -> 2
            x in 83.0..804.0 && y>=top && y<=bottom -> 3
            else -> 0
        }
        return 0
    }
    if (hypot(x-x0,y-y0)>17) dragging = true
    if (region==2 && dragging && r>100) {
        residue += atan2(sin(a-angle),cos(a-angle))
        angle = a
        val unit = if (cursor<0) 0.052 else 0.32
        val n = (residue/unit).toInt()
        residue -= n*unit
        if (cursor>=0) cursor = (cursor+n).coerceIn(0,length()-1)
        else if (n!=0) { setLevel(volume+n); return 3 }
    }
    if (phase!=2) return 0
    if (region==3 && cursor<0 && y0>=bottom-135)
        return 1000+((x-124)/639*1000).toInt().coerceIn(0,1000)
    if (region==3 && cursor>=0 && abs(y-y0)>45) {
        cursor = (cursor+((y0-y)/90).roundToInt()).coerceIn(0,length()-1)
        return 0
    }
    if (dragging) return 0
    when (region) {
        1 -> return choose()
        2 -> when {
            abs(dx)>abs(dy) -> {
                val n = if (dx>0) 1 else -1
                if (cursor>=0) cursor = (cursor+n).mod(length())
                else { list.step(n); return 2 }
            }
            dy<0 -> if (cursor<0) cursor = 0 else back()
            else -> { cursor = -1; themePicker=false; return 1 }
        }
        3 -> {
            if (cursor<0) return 1
            val offset = y-top-85
            val i = (offset/rowHeight()).toInt()+firstRow()
            if (offset<0) back()
            else if (i<length()) { cursor=i; return choose() }
        }
    }
    return 0
}
