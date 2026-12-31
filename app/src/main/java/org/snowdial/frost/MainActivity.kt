package org.snowdial.frost

import android.app.Activity
import android.content.Intent
import android.graphics.*
import android.media.*
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.OpenableColumns
import android.view.*
import android.widget.Toast
import org.json.JSONArray
import theme as skinId
import frame
import level
import track
import count
import touch
import appendSong
import selectSong
import nextSong
import setLevel
import restoreTheme
import menu
import back
import clicks
import setClicks
import effects
import feedback
import shouldClick
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("frost",0) }
    private val player = MediaPlayer()
    private val artworkWorker = Executors.newSingleThreadExecutor()
    private var cover:Bitmap? = null
    @Volatile private var generation=0
    private val ticks = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private var tickId=0
    private val files = mutableListOf<Uri>()
    private lateinit var panel: Panel
    private var ready = false
    private var autoplay = false
    private var gainUntil = 0L
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val focus by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { if (it<0 && ready) { player.pause(); panel.invalidate() } }.build()
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        restoreTheme(prefs.getInt("theme",0))
        setClicks(prefs.getBoolean("clicks",true))
        assets.openFd("click.wav").use { tickId=ticks.load(it,1) }
        setLevel(prefs.getInt("volume",75))
        val saved = JSONArray(prefs.getString("files","[]"))
        repeat(saved.length()) { add(Uri.parse(saved.getString(it))) }
        selectSong(prefs.getInt("track",0).coerceIn(0,count()-1))
        panel = Panel()
        setContentView(panel)
        if (android.os.Build.VERSION.SDK_INT>=33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT
            ) { navigateBack() }
        }
        player.setOnPreparedListener {
            ready=true
            volume()
            if (autoplay) startAudio()
            panel.invalidate()
        }
        player.setOnCompletionListener { nextSong(); load(true) }
        player.setOnErrorListener { _,_,_ -> failed(); true }
        load(false)
    }

    @Suppress("DEPRECATION")
    override fun onWindowFocusChanged(hasFocus:Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.apply {
                systemBarsBehavior=WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.systemBars())
            }
        } else {
            window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        }
    }

    private fun startAudio() {
        if (audio.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED) player.start()
    }
    private fun volume() {
        val v=level()/100f
        player.setVolume(v,v)
    }
    private fun failed() {
        ready=false
        Toast.makeText(this,"Не удалось открыть трек. Выберите другой.",Toast.LENGTH_SHORT).show()
        panel.invalidate()
    }
    private fun readArtwork(index:Int) {
        cover=null
        val id=++generation
        val uri=if (index>=3) files[index-3] else null
        artworkWorker.execute {
            if (id!=generation) return@execute
            val bitmap=runCatching {
                val reader=MediaMetadataRetriever()
                val bytes=try {
                    if(uri==null) assets.openFd("$index.ogg").use {
                        reader.setDataSource(it.fileDescriptor,it.startOffset,it.length)
                    } else reader.setDataSource(this,uri)
                    reader.embeddedPicture?.takeIf { it.isNotEmpty() }
                } catch (_:Exception) { null } finally { reader.release() } ?: run {
                    val stream=if(uri==null) assets.open("$index.ogg") else contentResolver.openInputStream(uri)
                    stream?.use { oggPicture(it) }
                }
                if(bytes==null || bytes.size>12*1024*1024) return@runCatching null
                val options=BitmapFactory.Options().apply { inJustDecodeBounds=true }
                BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
                val size=maxOf(options.outWidth,options.outHeight)
                if(size !in 1..16000) return@runCatching null
                options.inJustDecodeBounds=false
                options.inSampleSize=1
                while(size/options.inSampleSize>1024) options.inSampleSize*=2
                BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
            }.onFailure { android.util.Log.d("FrostCover",it.javaClass.simpleName) }.getOrNull()
            runOnUiThread {
                if(id==generation && !isDestroyed) {
                    cover=bitmap
                    panel.invalidate()
                }
            }
        }
    }
    private fun load(play: Boolean) {
        readArtwork(track())
        ready=false
        autoplay=play
        player.reset()
        player.setAudioAttributes(attributes)
        prefs.edit().putInt("track",track()).apply()
        try {
            if (track()<3) assets.openFd("${track()}.ogg").use {
                player.setDataSource(it.fileDescriptor,it.startOffset,it.length)
            } else player.setDataSource(this,files[track()-3])
            player.prepareAsync()
        } catch (_:Exception) { failed() }
    }
    private fun add(uri: Uri) {
        if (uri in files) return
        files.add(uri)
        if (count()>=files.size+3) return
        val name = runCatching {
            contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {
                if(it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull()
        appendSong(name?.substringBeforeLast('.') ?: "Трек ${files.size}")
    }
    @Deprecated("System document picker")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode!=10 || resultCode!=RESULT_OK || data==null) return
        val clip=data.clipData
        val items=if(clip!=null) List(clip.itemCount){clip.getItemAt(it).uri} else listOfNotNull(data.data)
        if(items.isEmpty()) return
        items.forEach {
            runCatching { contentResolver.takePersistableUriPermission(it,Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            add(it)
        }
        prefs.edit().putString("files",JSONArray(files.map { it.toString() }).toString()).apply()
        selectSong(files.indexOf(items.first())+3)
        load(true)
        panel.invalidate()
    }
    private fun act(code:Int) {
        when(code) {
            1 -> if(!ready) load(true) else if(player.isPlaying) {
                player.pause()
                audio.abandonAudioFocusRequest(focus)
            } else startAudio()
            2 -> load(true)
            3 -> {
                if(ready) volume()
                gainUntil=SystemClock.uptimeMillis()+1100
                prefs.edit().putInt("volume",level()).apply()
            }
            4 -> startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                type="audio/*"
                addCategory(Intent.CATEGORY_OPENABLE)
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true)
            },10)
            5 -> prefs.edit().putInt("theme",skinId()).apply()
            6 -> prefs.edit().putBoolean("clicks",clicks()).apply()
            in 1000..2000 -> if(ready) player.seekTo((code-1000)*player.duration.toLong()/1000,MediaPlayer.SEEK_CLOSEST)
        }
        panel.invalidate()
    }
    private fun navigateBack() {
        if(menu()>=0) { back(); panel.invalidate() } else moveTaskToBack(true)
    }
    // API 33+ uses the dispatcher registered in onCreate. Older Android needs this override.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Deprecated("Fallback for Android 8 through 12")
    override fun onBackPressed() = navigateBack()
    override fun onDestroy() {
        audio.abandonAudioFocusRequest(focus)
        generation++
        artworkWorker.shutdownNow()
        ticks.release()
        player.release()
        super.onDestroy()
    }

    inner class Panel : View(this@MainActivity) {
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val art=listOf("Polar","Ruby","Taiga").map { name ->
            lazy { assets.open("skins/$name.png").use { BitmapFactory.decodeStream(it) } }
        }
        private val scale get()=minOf(width/887f,height/1774f)
        private val leftEdge get()=(width-887*scale)/2
        private val topEdge get()=(height-1774*scale)/2
        private val shine=LinearGradient(-165f,0f,165f,68f,
            intArrayOf(0x00ffffff,0x12ffffff,0x31fff6dc,0x0affffff,0x00ffffff),
            floatArrayOf(0f,.37f,.47f,.54f,1f),Shader.TileMode.CLAMP)
        private val matrix=Matrix()
        private val fxPaint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val pressed=Path()
        private val shade=RadialGradient(0f,0f,1f,intArrayOf(0x52050d21,0x33050d21,0),
            floatArrayOf(0f,.66f,1f),Shader.TileMode.CLAMP)
        private fun drawEffects(c:Canvas, image:Bitmap, now:Long) {
            val a=effects(now).split(' ')
            fun n(i:Int)=a[i].toFloat()
            val depth=n(4)/100f
            if (depth>0) {
                val x=n(1); val y=n(2); val r=n(3)
                c.save()
                pressed.reset()
                pressed.addCircle(x,y,r,Path.Direction.CW)
                c.clipPath(pressed)
                c.translate(0f,7*depth)
                c.scale(1-.034f*depth,1-.034f*depth,x,y)
                c.drawBitmap(image,0f,0f,paint)
                c.restore()
                matrix.setScale(r*1.3f,r*1.3f)
                matrix.postTranslate(x,y-22)
                shade.setLocalMatrix(matrix)
                fxPaint.shader=shade
                fxPaint.alpha=(255*depth).toInt()
                c.drawCircle(x,y-22,r*1.3f,fxPaint)
            }
            matrix.setTranslate(n(0),836f)
            shine.setLocalMatrix(matrix)
            fxPaint.shader=shine
            fxPaint.alpha=255
            c.drawRect(0f,0f,887f,1774f,fxPaint)
            fxPaint.shader=null
            fxPaint.color=Color.WHITE
            for(i in 5 until a.size step 4) {
                val x=n(i); val y=n(i+1); val r=n(i+2)
                fxPaint.alpha=a[i+3].toInt()
                if(skinId()==0) c.drawRect(x-r,y-r,x+r,y+r,fxPaint)
                else c.drawCircle(x,y,r,fxPaint)
            }
            fxPaint.alpha=255
            postInvalidateDelayed(if(depth>0) 16 else 40)
        }
        private fun artwork(c:Canvas,src:Bitmap,target:RectF) {
            val size=minOf(target.width(),target.height())
            val s=minOf(size/src.width,size/src.height)
            val dx=s*src.width/2; val dy=s*src.height/2
            val x=target.centerX(); val y=target.centerY()
            if(skinId()!=1) c.drawRect(target,fxPaint.apply{color=0x65041928})
            val area=RectF(x-dx,y-dy,x+dx,y+dy)
            c.save()
            pressed.reset()
            pressed.addRoundRect(area,12f,12f,Path.Direction.CW)
            c.clipPath(pressed)
            c.drawBitmap(src,null,area,paint)
            c.restore()
        }
        private var lastDisplay=""
        private var parsed=emptyList<List<String>>()
        override fun onDraw(canvas:Canvas) {
            val skin=skinId()
            val image=art[skin].value
            canvas.drawColor(0xff111a25.toInt())
            canvas.save()
            canvas.translate(leftEdge,topEdge)
            canvas.scale(scale,scale)
            val bounds=when(skin) {
                0 -> RectF(29f,76f,857f,1697f)
                1 -> RectF(25f,78f,860f,1710f)
                else -> RectF(40f,40f,846f,1732f)
            }
            val radius=floatArrayOf(91f,77f,64f)[skin]
            canvas.clipPath(Path().apply { addRoundRect(bounds,radius,radius,Path.Direction.CW) })
            canvas.drawBitmap(image,0f,0f,paint)
            val playing=ready && player.isPlaying
            val gain=SystemClock.uptimeMillis()<gainUntil
            val display=frame(if(ready) player.currentPosition else 0,if(ready) player.duration else 0,playing,gain)
            if(lastDisplay!=display) {
                lastDisplay=display
                parsed=display.trimEnd().lines().map { it.split(' ',limit=if(it.startsWith('I')) 9 else 8) }
            }
            for(p in parsed) {
                fun v(i:Int)=p[i].toFloat()
                val x=v(1); val y=v(2)
                if(p[0]!="I") paint.color=Color.parseColor("#"+p[5])
                when(p[0]) {
                    "R" -> canvas.drawRoundRect(x,y,x+v(3),y+v(4),v(6),v(6),paint)
                    "I" -> {
                        val target=RectF(v(5),v(6),v(5)+v(7),v(6)+v(8))
                        canvas.drawBitmap(image,Rect(x.toInt(),y.toInt(),(x+v(3)).toInt(),(y+v(4)).toInt()),target,paint)
                        cover?.let { artwork(canvas,it,target) }
                    }
                    "T" -> {
                        paint.typeface=Typeface.create(if(skin==0) "monospace" else "sans-serif",p[6].toInt())
                        paint.textAlign=Paint.Align.CENTER
                        paint.textSize=v(3)
                        val text=p.getOrElse(7){""}
                        val width=v(4)
                        paint.textSize*= (width/paint.measureText(text).coerceAtLeast(1f)).coerceIn(.75f,1f)
                        val end=paint.breakText(text,true,width,null)
                        val value=if(end<text.length) text.take((end-1).coerceAtLeast(0))+"…" else text
                        canvas.drawText(value,x,y-(paint.ascent()+paint.descent())/2,paint)
                    }
                }
            }
            drawEffects(canvas,image,SystemClock.uptimeMillis())
            canvas.restore()
        }
        override fun onTouchEvent(e:MotionEvent):Boolean {
            val phase=when(e.actionMasked) {
                MotionEvent.ACTION_DOWN -> 0
                MotionEvent.ACTION_MOVE -> 1
                MotionEvent.ACTION_UP -> 2
                MotionEvent.ACTION_CANCEL -> 3
                else -> return true
            }
            val before=menu()
            val x=((e.x-leftEdge)/scale).toDouble()
            val y=((e.y-topEdge)/scale).toDouble()
            val now=SystemClock.uptimeMillis()
            feedback(phase,x,y,now)
            if(phase==3) { invalidate(); return true }
            val code=touch(phase,x,y)
            if(shouldClick(now,code==3 || (phase==1 && before!=menu()))) {
                val v=level()*.006f
                ticks.play(tickId,v,v,1,0,if(phase==0) .89f else 1.06f)
            }
            if(phase==2 || before!=menu()) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            act(code)
            return true
        }
    }
}
