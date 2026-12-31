import kotlin.math.*

private val centers = intArrayOf(1222,1254,1335)
internal fun wheelY() = centers[theme()]
private var audible = true
fun clicks() = audible
fun setClicks(enabled:Boolean) { audible=enabled }
private var start = -10000L
private var released = -10000L
private var buttonX = 0
private var buttonY = 0
private var center = false
private var lastTick = -10000L
private var lastX = 443.0
private var interacted = -10000L
private var detent = false
private var down = false

// Called before the dial action so the hit test always uses the original skin.
fun feedback(phase:Int,x:Double,y:Double,now:Long) {
    detent=false
    lastX=x.coerceIn(0.0,887.0)
    interacted=now
    val dx=x-443
    val dy=y-wheelY()
    val r=hypot(dx,dy)
    if (phase==0) {
        down=r<338
        if (!down) return
        start=now
        center=r<126
        val distance=intArrayOf(237,251,244)[theme()]
        buttonX=443
        buttonY=wheelY()
        if (!center) {
            if(abs(dx)>abs(dy)) buttonX+=distance*dx.sign.toInt()
            else buttonY+=distance*dy.sign.toInt()
        }
        detent=true
    } else if (down && (phase>=2 || hypot(x-buttonX,y-buttonY)>145)) {
        down=false
        released=now
    }
}
fun shouldClick(now:Long,moved:Boolean):Boolean {
    if (!audible || (!detent && !moved) || now-lastTick<42) return false
    lastTick=now
    detent=false
    return true
}

// Fixed-width prefix: reflection x, button x/y, radius, depth %. Remaining
// quadruples are snowflake x/y, radius and alpha on the 887 × 1774 grid.
fun effects(now:Long):String = buildString {
    val t=now/1000.0
    val idle=445+425*sin(t*.53)
    val weight=exp(-(now-interacted).coerceAtLeast(0)/720.0)
    val glint=(idle+(lastX-idle)*weight).roundToInt()
    val depth=when {
        down -> ((now-start)/68.0).coerceIn(.18,1.0)
        now-released in 0..165 -> (1-(now-released)/165.0).pow(2)
        else -> 0.0
    }
    append("$glint $buttonX $buttonY ${if(center) 121 else 81} ${(depth*100).roundToInt()}")
    if(menu()>=0) return@buildString
    val area=when(theme()) {
        0 -> intArrayOf(102,262,681,216,35)
        1 -> intArrayOf(123,305,310,316,26)
        else -> intArrayOf(58,147,771,490,62)
    }
    val (left,top,w,h,n)=area
    repeat(n) { i ->
        val r=2+(i*7%5)
        val y=(i*109.3+t*(19+8*r+i%7))%h
        val x=(i*173.7+w+sin(i*4.1+t*.91)*13+sin(t*.38)*12)%w
        val fade=minOf(1.0,y/27,(h-y)/27,x/12,(w-x)/12)
        val alpha=((80+20*r)*fade).toInt()
        append(" ${left+x.toInt()} ${top+y.toInt()} $r $alpha")
    }
}
