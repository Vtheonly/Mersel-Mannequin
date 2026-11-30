package com.mersel.mannequin
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ActivityScenario
import org.junit.Test
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)
class LaunchTest {
    @Test fun activityLaunchesAndCloses() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { check(!it.isFinishing) }
        }
    }
}
