package com.supersantsikhi.app
import androidx.compose.material3.Text
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk=[36])
class ShotTest { @Test fun a() { captureRoboImage("build/shots/a.png") { Text("ਸਤਿ hello") } } }
