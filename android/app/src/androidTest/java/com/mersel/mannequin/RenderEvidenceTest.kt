package com.mersel.mannequin

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min

/** Captures real device frames. Pixel checks detect blank rendering, not visual correctness. */
@RunWith(AndroidJUnit4::class)
class RenderEvidenceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun descendants(view: View): List<View> {
        val result=mutableListOf(view)
        if(view is ViewGroup) for(i in 0 until view.childCount) result+=descendants(view.getChildAt(i))
        return result
    }

    private fun views(activity: MainActivity)=descendants(activity.window.decorView)

    private fun settle() {
        instrumentation.waitForIdleSync()
        SystemClock.sleep(400)
        instrumentation.waitForIdleSync()
    }

    private fun select(scenario: ActivityScenario<MainActivity>, index: Int, choice: Int) {
        scenario.onActivity { activity -> views(activity).filterIsInstance<Spinner>()[index].setSelection(choice) }
        settle()
        scenario.onActivity { activity ->
            check(views(activity).filterIsInstance<Spinner>()[index].selectedItemPosition==choice)
        }
    }

    private fun toggle(scenario: ActivityScenario<MainActivity>, name: String, enabled: Boolean) {
        var expand=false
        scenario.onActivity { activity ->
            expand=!views(activity).filterIsInstance<Switch>().single { it.text.toString()==name }.isShown
        }
        if(expand)press(scenario,"Tools")
        scenario.onActivity { activity ->
            val control=views(activity).filterIsInstance<Switch>().single { it.text.toString()==name }
            check(control.isShown) { "Switch hidden: $name" }
            // CompoundButton can toggle even when performClick reports no click listener.
            if(control.isChecked!=enabled) control.performClick()
            check(control.isChecked==enabled)
        }
        settle()
        if(expand)press(scenario,"Done")
    }

    private fun press(scenario: ActivityScenario<MainActivity>, name: String) {
        scenario.onActivity { activity ->
            val control=views(activity).filterIsInstance<Button>().single { it.text.toString()==name }
            check(control.isShown) { "Button hidden: $name" }
            check(control.performClick())
        }
        settle()
    }

    private fun scrub(scenario: ActivityScenario<MainActivity>, percent: Int) {
        scenario.onActivity { activity ->
            val bar=views(activity).filterIsInstance<SeekBar>().single {
                it.contentDescription=="Wrapped ↔ flat paper"
            }
            check(bar.width>bar.paddingLeft+bar.paddingRight)
            val x=bar.paddingLeft+(bar.width-bar.paddingLeft-bar.paddingRight)*percent/100f
            val y=bar.height/2f
            val now=SystemClock.uptimeMillis()
            listOf(MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP).forEach { action ->
                val event=MotionEvent.obtain(now,SystemClock.uptimeMillis(),action,x,y,0)
                try { bar.dispatchTouchEvent(event) } finally { event.recycle() }
            }
            check(kotlin.math.abs(bar.progress-percent)<=2) { "Unexpected scrub progress: ${bar.progress}" }
        }
        settle()
    }

    private fun awaitRenderer(scenario: ActivityScenario<MainActivity>) {
        val end=SystemClock.uptimeMillis()+60_000
        while(SystemClock.uptimeMillis()<end) {
            var ready=false
            scenario.onActivity { activity ->
                val labels=views(activity).filterIsInstance<TextView>().map { it.text.toString() }
                check(labels.none { it.startsWith("3D initialization failed:") || it.startsWith("Geometry failed:") }) {
                    labels.joinToString(" | ")
                }
                // Still capture actual pixels on an explicit runtime failure rather than
                // timing out without diagnostic screenshots.
                ready=labels.any { it.startsWith("Interactive 3D") || it.startsWith("3D viewport unavailable") }
            }
            if(ready) { settle(); return }
            SystemClock.sleep(250)
        }
        error("Renderer did not report readiness")
    }

    private fun assertViewportVerified(scenario: ActivityScenario<MainActivity>) {
        scenario.onActivity { activity ->
            assertTrue("Application did not verify a visible viewport",
                views(activity).filterIsInstance<TextView>().any { it.text.toString().startsWith("Interactive 3D") })
        }
    }

    private fun capture(scenario: ActivityScenario<MainActivity>, name: String) {
        lateinit var surface: SurfaceView
        var width=0; var height=0
        scenario.onActivity { activity ->
            surface=views(activity).filterIsInstance<SurfaceView>().single()
            width=surface.width; height=surface.height
        }
        check(width>0 && height>0)
        val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
        try {
            var result=PixelCopy.ERROR_SOURCE_NO_DATA
            for(attempt in 1..24) {
                val latch=CountDownLatch(1)
                PixelCopy.request(surface,bitmap,{ code -> result=code; latch.countDown() },Handler(Looper.getMainLooper()))
                check(latch.await(5,TimeUnit.SECONDS)) { "PixelCopy timeout" }
                if(result==PixelCopy.SUCCESS) {
                    var low=255;var high=0
                    for(j in 0..12)for(i in 0..12) {
                        val p=bitmap.getPixel(i*(width-1)/12,j*(height-1)/12)
                        val l=(((p shr 16) and 255)+((p shr 8) and 255)+(p and 255))/3
                        low=min(low,l);high=max(high,l)
                    }
                    if(high-low>=20 || attempt==24)break
                }
                SystemClock.sleep(500)
            }
            check(result==PixelCopy.SUCCESS) { "PixelCopy failed: $result" }
            val context=instrumentation.targetContext
            val dir=File(context.filesDir,"visual-evidence").apply { mkdirs() }
            File(dir,"$name-viewport.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
            val full=requireNotNull(instrumentation.uiAutomation.takeScreenshot())
            try {
                File(dir,"$name-screen.png").outputStream().use { check(full.compress(Bitmap.CompressFormat.PNG,100,it)) }
            } finally { full.recycle() }
            // Reject a uniform viewport; this is only a smoke check, not an approval baseline.
            var low=255; var high=0
            val buckets=mutableSetOf<Int>()
            for(j in 0..24) for(i in 0..24) {
                val p=bitmap.getPixel(i*(width-1)/24,j*(height-1)/24)
                val r=(p shr 16) and 255; val g=(p shr 8) and 255; val b=p and 255
                val l=(r+g+b)/3
                low=min(low,l); high=max(high,l)
                buckets+=((r/16)*256+(g/16)*16+b/16)
            }
            assertTrue("Blank or near-uniform viewport: $name",high-low>=20 && buckets.size>=5)
        } finally { bitmap.recycle() }
    }

    private fun inspectAndReturn(scenario: ActivityScenario<MainActivity>) {
        fun progress():Int {
            var value=-1
            scenario.onActivity { activity ->
                value=views(activity).filterIsInstance<SeekBar>().single {
                    it.contentDescription=="Wrapped ↔ flat paper"
                }.progress
            }
            return value
        }
        val before=progress()
        press(scenario,"Inspect pattern")
        val root=requireNotNull(instrumentation.uiAutomation.rootInActiveWindow)
        check(root.findAccessibilityNodeInfosByText("PATTERN INSPECTOR").isNotEmpty()) {
            "Pattern inspector was not opened"
        }
        val dir=File(instrumentation.targetContext.filesDir,"visual-evidence").apply { mkdirs() }
        val screenshot=requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            File(dir,"pattern-inspector-screen.png").outputStream().use {
                check(screenshot.compress(Bitmap.CompressFormat.PNG,100,it))
            }
        } finally { screenshot.recycle() }
        instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        settle()
        check(progress()==before) { "Opening inspector changed the paper progress" }
    }

    @Test fun captureIndependentUnlitProbe() {
        val intent=android.content.Intent(instrumentation.targetContext,MainActivity::class.java)
            .putExtra("com.mersel.mannequin.RENDER_PROBE",true)
        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            awaitRenderer(scenario)
            capture(scenario,"00-independent-unlit-probe")
            assertViewportVerified(scenario)
            val file=File(instrumentation.targetContext.filesDir,"visual-evidence/00-independent-unlit-probe-viewport.png")
            val image=requireNotNull(android.graphics.BitmapFactory.decodeFile(file.absolutePath))
            try {
                // Red, green and blue dominance must occur in substantial interior regions.
                // A clear color, UI overlay or noise cannot satisfy this check.
                var red=0;var green=0;var blue=0
                for(y in 0 until image.height step 3) for(x in 0 until image.width step 3) {
                    val pixel=image.getPixel(x,y)
                    val r=android.graphics.Color.red(pixel)
                    val g=android.graphics.Color.green(pixel)
                    val b=android.graphics.Color.blue(pixel)
                    if(r>g+35 && r>b+35)red++
                    if(g>r+35 && g>b+35)green++
                    if(b>r+35 && b>g+35)blue++
                }
                assertTrue("Unlit probe colors missing: red=$red green=$green blue=$blue",
                    minOf(red,green,blue)>=20)
            } finally { image.recycle() }
        }
    }

    @Test fun captureLessonAndPatternStates() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            awaitRenderer(scenario)
            capture(scenario,"01-front-clean")
            assertViewportVerified(scenario)
            toggle(scenario,"Reference",true)
            capture(scenario,"02-front-reference")
            select(scenario,0,1)
            toggle(scenario,"Reference",true)
            press(scenario,"Correct")
            capture(scenario,"03-side-correct")
            press(scenario,"Focus line")
            capture(scenario,"04-side-waist-closeup")
            press(scenario,"Side")
            press(scenario,"Incorrect")
            capture(scenario,"05-side-incorrect")
            toggle(scenario,"Compare",true)
            capture(scenario,"06-side-comparison")
            select(scenario,0,2)
            toggle(scenario,"Reference",true)
            press(scenario,"Correct")
            capture(scenario,"07-back-correct")
            press(scenario,"Incorrect")
            capture(scenario,"08-back-incorrect")
            toggle(scenario,"Compare",true)
            capture(scenario,"09-back-comparison")
            select(scenario,0,4)
            capture(scenario,"garment-front")
            press(scenario,"Side")
            capture(scenario,"garment-side")
            press(scenario,"Back")
            capture(scenario,"garment-back")
            select(scenario,0,3)
            // Regression: the matching-piece switch must exist, be reachable, and change state.
            toggle(scenario,"Show matching pieces",false)
            toggle(scenario,"Show matching pieces",true)
            for(panel in panels.indices) {
                select(scenario,2,panel)
                for(progress in listOf(0,25,50,75,100)) {
                    scrub(scenario,progress)
                    capture(scenario,"panel-$panel-progress-$progress")
                    if(panel==0 && progress==50)inspectAndReturn(scenario)
                }
            }
        }
    }
}
