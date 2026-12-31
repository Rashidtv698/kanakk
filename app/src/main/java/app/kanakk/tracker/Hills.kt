package app.kanakk.tracker

import android.graphics.*
import kotlin.math.*
import kotlin.random.Random

// Shared by Compose and the launcher. All artwork is drawn in a 960 × 480 viewport.
object Hills {
    private val day by lazy { paintScene(false) }
    private val night by lazy { paintScene(true) }
    fun scene(dark: Boolean): Bitmap = if (dark) night else day
    private val smallDay by lazy { Bitmap.createScaledBitmap(day, 640, 280, true) }
    private val smallNight by lazy { Bitmap.createScaledBitmap(night, 640, 280, true) }
    fun header(dark: Boolean) = if (dark) smallNight else smallDay

    private fun paintScene(night: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap(960,480,Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        val rng = Random(2027)
        fun tone(a: Int,b: Int) = (if (night) b else a) or 0xff000000.toInt()
        val pen = Paint(Paint.ANTI_ALIAS_FLAG)
        fun ink(col: Int): Paint {
            pen.shader = null
            pen.style = Paint.Style.FILL
            pen.color = col
            return pen
        }
        fun line(x: Float,y: Float,u: Float,v: Float,col: Int,w: Float = 1f) {
            ink(col).strokeWidth = w
            c.drawLine(x,y,u,v,pen)
        }
        fun poly(col: Int, vararg points: Int) {
            val path = Path()
            path.moveTo(points[0].toFloat(),points[1].toFloat())
            for (i in 2 until points.size step 2) path.lineTo(points[i].toFloat(),points[i+1].toFloat())
            path.close()
            c.drawPath(path,ink(col))
        }
        val sky = tone(0x005747,0x032821)
        pen.shader = RadialGradient(770f,165f,550f,tone(0x52aa92,0x236272),sky,Shader.TileMode.CLAMP)
        c.drawPaint(pen)
        if (night) repeat(76) {
            c.drawCircle(376f+rng.nextInt(584),rng.nextFloat()*205, rng.nextFloat()*1.9f,ink(0xaffff6d4.toInt()))
        }
        c.drawCircle(744f,144f,if (night) 54f else 75f,ink(tone(0xffd455,0xfff3ca)))
        poly(tone(0x589d82,0x225363),340,242,512,209,578,184,619,176,646,158,665,162,721,188,760,179,836,200,960,144,960,370,340,370)
        poly(tone(0x358373,0x163f4d),290,254,509,223,592,201,644,166,676,175,728,195,773,188,809,208,960,163,960,390,290,390)
        poly(tone(0x105c50,0x0d3036),216,285,487,224,551,242,615,207,651,223,688,207,752,221,829,186,882,178,960,119,960,422,216,422)
        poly(tone(0x08493d,0x0a2829),0,322,240,300,495,272,590,288,758,242,960,208,960,480,0,480)
        fun hill(base: Float, slope: Float, rise: Float, light: Int, mid: Int, shade: Int, spacing: Float) {
            fun crest(x: Float) = base - x*slope + rise*sin(x/175f)
            val clip = Path().apply {
                moveTo(0f,490f)
                for (x in 0..960 step 4) lineTo(x.toFloat(),crest(x.toFloat()))
                lineTo(960f,490f)
                close()
            }
            c.save()
            c.clipPath(clip)
            c.drawColor(shade)
            // Each row of tea bushes follows the contour, with a shaded furrow below it.
            for (row in 0..19) {
                val offset = spacing*row + row*row*.55f
                val p = Path()
                fun top(x: Float) = crest(x) + offset + row*3f*sin(x/100f + row*.25f)
                for (x in 0..960 step 3) {
                    val xx = x.toFloat()
                    val y = top(xx)
                    if (x == 0) p.moveTo(xx,y) else p.lineTo(xx,y)
                }
                val width = spacing + row * 1.15f
                for ((fraction,col) in listOf(.96f to mid,.52f to light)) {
                    c.save()
                    c.translate(0f,width*fraction*.5f)
                    ink(col).style = Paint.Style.STROKE
                    pen.strokeWidth = width*fraction
                    c.drawPath(p,pen)
                    c.restore()
                }
                for (i in 0 until 1450) {
                    val x = rng.nextFloat()*960f
                    val y = top(x) + rng.nextFloat()*width
                    if (y > 485) continue
                    val col = when(rng.nextInt(5)) {
                        0 -> shade
                        1 -> mid
                        else -> light
                    }
                    ink(col).alpha = rng.nextInt(45,195)
                    c.drawOval(x,y-1.7f,x+rng.nextFloat()*6f,y+1.3f,pen)
                }
            }
            c.restore()
        }
        hill(345f,.11f,22f,tone(0x6d9f37,0x21433d),tone(0x286020,0x122e2d),tone(0x103d24,0x061e1e),12f)
        hill(485f,.27f,23f,tone(0x9ecd32,0x396245),tone(0x478118,0x1a4139),tone(0x174823,0x092b29),21f)
        fun palm(x: Float, y: Float, scale: Float, lean: Float) {
            c.save()
            c.translate(x,y)
            c.rotate(lean)
            c.scale(scale,scale)
            val dark = tone(0x082c1f,0x011a1a)
            poly(dark,-6,0,-3,-75,-11,-155,-5,-155,4,-76,7,0)
            line(2f,-3f,-1f,-78f,tone(0x90753c,0x295754),2f)
            c.translate(-8f,-153f)
            for (side in listOf(-1f,1f)) {
                c.save()
                c.scale(side,1f)
                for (j in 0..3) {
                    val reach = floatArrayOf(32f,62f,67f,46f)[j]
                    val dy = floatArrayOf(-36f,-13f,17f,44f)[j]
                    val bend = floatArrayOf(13f,22f,24f,16f)[j]
                    fun height(t: Float) = t*dy - bend*sin(t*3.14159f)
                    for (i in 0..32) {
                        val t = i/32f
                        val u = t*reach
                        val v = height(t)
                        val length = (6+10*sin(t*3.14f))*(.74f+rng.nextFloat()*.4f)
                        line(u,v,u+length*.56f,v+length,dark,2.5f)
                        line(u,v,u+3,v-length*.23f,if(i%3==0) tone(0x70952e,0x16403d) else dark,2.5f)
                        if (i>0) line(u,v,u-reach/32,height(t-1f/32),dark,3f)
                    }
                }
                c.restore()
            }
            c.restore()
        }
        palm(923f,264f,1.05f,5f)
        palm(868f,305f,.91f,-7f)
        palm(590f,395f,.69f,2f)
        // Terracotta roof and the warm windows of the hillside house.
        poly(tone(0xffe1a5,0x946138),785,313,868,309,867,364,785,365)
        poly(tone(0xfff3cc,0x684730),868,309,926,316,926,370,867,364)
        poly(tone(0x6d3019,0x231e21),761,317,824,278,894,274,949,317,861,322)
        poly(tone(0xc15324,0x553331),764,311,823,277,893,273,860,311)
        poly(tone(0xe57c31,0x754335),860,311,893,273,943,312)
        for (i in 0..9) line(782f+8*i,308f,830f+6*i,278f,tone(0xf2a043,0x97593c),1.4f)
        for(x in listOf(795f,825f,850f,887f,907f)) {
            c.drawRect(x,329f,x+10f,if (x==825f) 364f else 346f,ink(tone(0x452e1b,0xffcd63)))
        }
        hill(455f,.082f,27f,tone(0x82b72c,0x305e40),tone(0x245f20,0x12382b),tone(0x082f19,0x051e20),26f)
        // Keep the label area quiet at all screen widths.
        pen.shader = LinearGradient(0f,0f,710f,0f,intArrayOf(sky,sky,sky and 0x00ffffff),floatArrayOf(0f,.49f,1f),Shader.TileMode.CLAMP)
        pen.alpha = 255
        c.drawRect(0f,0f,960f,480f,pen)
        hill(400f,.00f,30f,tone(0x538d2e,0x173c33),tone(0x164523,0x102d28),tone(0x092f1a,0x061d19),19f)
        hill(568f,.19f,24f,tone(0x9bca2c,0x467341),tone(0x427619,0x20412d),tone(0x113e1c,0x0a241c),33f)
        return bitmap
    }
}