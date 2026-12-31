internal fun screenTop() = intArrayOf(178,193,58)[theme()]
internal fun screenBottom() = intArrayOf(767,773,915)[theme()]
internal fun rowHeight() = (screenBottom()-screenTop()-100)/5
private fun clock(ms: Int) = "${ms/60000}:" + (ms/1000%60).toString().padStart(2,'0')

// Small display list shared by Canvas and QPainter. Coordinates are physical skin pixels.
// R: rounded rectangle, T: centred text with a maximum width, I: copy artwork region.
private fun queueSize() = count()
fun frame(position: Int, duration: Int, playing: Boolean, gain: Boolean): String = buildString {
    val polar = theme()==0
    val dark = theme()==2
    val paper = if (polar) "badeff" else if (dark) "04191e" else "fbf5eb"
    val ink = if (polar) "072a56" else if (dark) "fff8e9" else "262423"
    val accent = if (polar) ink else if (dark) "f3cf92" else "0968df"
    val top = screenTop()
    val bottom = screenBottom()
    val left = if (dark) 57 else 96
    val width = 887-left*2
    fun rect(x:Int,y:Int,w:Int,h:Int,c:String,r:Int=0) {
        if(w>0) appendLine("R $x $y $w $h $c $r")
    }
    fun text(s:String,x:Int,y:Int,size:Int,w:Int,c:String=ink,b:Int=1) {
        appendLine("T $x $y $size $w $c $b $s")
    }
    rect(left,top,width,bottom-top,paper,if(dark) 54 else 18)
    val heading = when {
        inThemes() -> "Тема плеера"
        menu()>=0 -> "Меню"
        gain -> "Громкость  ${level()}%"
        playing -> "Сейчас играет"
        else -> "На паузе"
    }
    text(if(menu()>=0) "‹" else if(playing) "▶" else "Ⅱ",156,top+42,44,68,accent)
    text(heading,443,top+42,43,475)
    text("${track()+1}/${queueSize()}",698,top+42,34,132,accent)
    rect(116,top+82,655,2,ink)
    if(menu()>=0) {
        val h = rowHeight()
        for(i in firstRow() until minOf(rows(),firstRow()+5)) {
            val y=top+85+(i-firstRow())*h
            if (i==menu()) rect(left+12,y+4,width-24,h-8,accent,10)
            text(row(i),443,y+h/2,39,width-51,if(i==menu()) paper else ink)
        }
        if (inThemes()) text("MENU  ·  Назад",443,bottom-58,33,595,ink,0)
        return@buildString
    }
    val song=title(track())
    val artist=if(track()<3) "Frost" else "Моя музыка"
    val label=when {
        gain -> "Громкость"
        shuffle() -> "$artist  ·  микс"
        else -> artist
    }
    when(theme()) {
        0 -> {
            appendLine("I 102 262 681 216 102 262 681 216")
            text(song,443,530,61,635)
            text(label,443,602,43,630,ink,0)
        }
        1 -> {
            appendLine("I 123 305 310 316 123 305 310 316")
            text(song,608,425,47,315)
            text(label,608,492,38,311,ink,0)
        }
        else -> {
            appendLine("I 58 147 771 490 58 147 771 490")
            text(song,443,685,59,700,ink,0)
            text(label,443,750,39,631,ink,0)
        }
    }
    val ratio = if(gain) level()/100.0 else (position.toDouble()/duration.coerceAtLeast(1)).coerceIn(0.0,1.0)
    val ty = when(theme()) { 0 -> 665; 1 -> 724; else -> 827 }
    text(if(gain) "0" else clock(position),178,ty,36,154)
    text(if(gain) "100" else "−"+clock((duration-position).coerceAtLeast(0)),695,ty,36,166)
    if (polar) {
        rect(124,700,639,39,ink)
        rect(128,704,631,31,paper)
        repeat((ratio*30).toInt()) { rect(130+it*21,707,18,25,ink) }
    } else {
        val y = if(dark) 854 else 667
        val h = if(dark) 10 else 18
        rect(124,y,639,h,if(dark) "526465" else "cac8c5",8)
        rect(124,y,(639*ratio).toInt(),h,accent,8)
        rect(110+(639*ratio).toInt(),y+h/2-14,28,28,accent,14)
    }
}

