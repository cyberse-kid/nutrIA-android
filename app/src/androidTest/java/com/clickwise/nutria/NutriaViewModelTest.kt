package com.clickwise.nutria

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class NutriaViewModelTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as Application

    // Carpeta propia: ni la foto ni los datos reales.
    private val dir = File(app.cacheDir, "test-vm")

    @Before
    fun emptyDir() {
        dir.deleteRecursively()
        dir.mkdirs()
    }

    private fun newViewModel(session: String? = null, url: String = "http://localhost:1"): NutriaViewModel {
        lateinit var model: NutriaViewModel
        // Archivo temporal y un puerto donde no escucha nadie: ni peticiones reales ni tocar la sesión real.
        val file = File(app.cacheDir, "test-session-vm.json")
        if (session == null) file.delete() else file.writeText(session)
        val api = Api(url, file)
        instrumentation.runOnMainSync { model = NutriaViewModel(app, api, dir) }
        return model
    }

    private fun NutriaViewModel.awaitPhoto() {
        val deadline = System.currentTimeMillis() + 5_000
        while (photo == null && System.currentTimeMillis() < deadline) Thread.sleep(50)
    }

    private fun NutriaViewModel.awaitProfile() {
        val deadline = System.currentTimeMillis() + 5_000
        while (profile == null && System.currentTimeMillis() < deadline) Thread.sleep(50)
    }

    /** Envía una foto pendiente a un servidor que contesta [reply] al crear la comida. */
    private fun sendPhoto(reply: String, check: (NutriaViewModel) -> Unit) {
        File(dir, "pending.jpg").outputStream().use {
            Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it)
        }
        FakeServer().use { server ->
            val noMeals = 200 to """{"meals":[]}"""
            // Las comidas al arrancar, el envío y la recarga.
            server.responses.addAll(listOf(noMeals, 200 to reply, noMeals))
            val model = newViewModel("""{"accessToken":"a","refreshToken":"r"}""", server.url)
            model.awaitPhoto()
            await { !model.loading }
            instrumentation.runOnMainSync { model.sendPhoto() }
            await { !model.sending && !model.loading }

            assertNull(model.photoError)
            assertNull(model.photo)
            assertFalse(File(dir, "pending.jpg").exists())
            check(model)
        }
    }

    private fun await(done: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!done() && System.currentTimeMillis() < deadline) Thread.sleep(50)
    }

    @Test
    fun sentPhotoStaysWithItsMealAfterLogout() {
        sendPhoto("""{"id":7}""") { model ->
            assertTrue(model.photoFile(7).exists())
            instrumentation.runOnMainSync { model.logout() }
            assertTrue(File(dir, "photos/7.jpg").exists())
        }
    }

    @Test
    fun unreadableReplyDoesNotAskToRetry() {
        sendPhoto("<html>") { assertFalse(File(dir, "photos").exists()) }
    }

    @Test
    fun photoSurvivesRestartUntilDiscarded() {
        val model = newViewModel()
        // La app de cámara escribe en esta misma dirección.
        app.contentResolver.openOutputStream(model.cameraTarget())!!.use {
            Bitmap.createBitmap(3264, 2448, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it)
        }
        instrumentation.runOnMainSync { model.onPhotoTaken() }
        model.awaitPhoto()
        assertEquals(1568, model.photo?.width)

        val restarted = newViewModel()
        restarted.awaitPhoto()
        assertEquals(1568, restarted.photo?.width)

        instrumentation.runOnMainSync { restarted.discard() }
        assertNull(restarted.photo)
    }

    @Test
    fun galleryPhotoWaitsForDescriptionAndIsNotSentAlone() {
        val source = File(app.cacheDir, "test-gallery.jpg")
        source.outputStream().use {
            Bitmap.createBitmap(3264, 2448, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it)
        }
        // Con sesión, un envío automático fallaría contra el puerto vacío y dejaría photoError.
        val model = newViewModel("""{"accessToken":"a","refreshToken":"r"}""")
        try {
            instrumentation.runOnMainSync { model.onPhotoPicked(Uri.fromFile(source)) }
            val deadline = System.currentTimeMillis() + 5_000
            while (model.preparing && System.currentTimeMillis() < deadline) Thread.sleep(50)
            Thread.sleep(500)

            assertEquals(1568, model.photo?.width)
            assertFalse(model.sending)
            assertNull(model.photoError)

            instrumentation.runOnMainSync { model.onNotesChange("a".repeat(600)) }
            assertEquals(MAX_NOTES, model.notes.length)

            Thread.sleep(500)
            val restarted = newViewModel()
            restarted.awaitPhoto()
            assertEquals(MAX_NOTES, restarted.notes.length)
        } finally {
            instrumentation.runOnMainSync { model.discard() }
            source.delete()
        }
        assertEquals("", model.notes)
    }

    @Test
    fun profileWithoutGoalIsReadAsMaintain() {
        File(dir, "profile.json").writeText(
            """{"sex":"MALE","age":30,"weightKg":80,"heightCm":180,"activity":"MODERATE"}""",
        )
        val model = newViewModel()
        model.awaitProfile()
        assertEquals(WeightGoal.MAINTAIN, model.profile?.goal)
        assertNull(model.profile?.neckCm)
    }

    @Test
    fun profileWithMeasuresKeepsThem() {
        File(dir, "profile.json").writeText(
            """{"sex":"FEMALE","age":30,"weightKg":60,"heightCm":165,"activity":"LIGHT","goal":"LIGHT_SURPLUS",
                "neckCm":32,"waistCm":70,"hipCm":95}""",
        )
        val model = newViewModel()
        model.awaitProfile()
        assertEquals(95.0, model.profile!!.hipCm!!, 0.0)
        assertEquals(WeightGoal.LIGHT_SURPLUS, model.profile?.goal)
    }

    @Test
    fun profileSurvivesRestartUntilLogout() {
        val profile = Profile(Sex.FEMALE, 30, 60.5, 165.0, ActivityLevel.LIGHT, neckCm = 32.0, waistCm = 70.0, goal = WeightGoal.MODERATE_DEFICIT)
        val model = newViewModel()
        instrumentation.runOnMainSync { model.saveProfile(profile) {} }
        model.awaitProfile()
        assertEquals(profile, model.profile)

        val restarted = newViewModel()
        restarted.awaitProfile()
        assertEquals(profile, restarted.profile)

        instrumentation.runOnMainSync { restarted.logout() }
        assertNull(restarted.profile)
        assertFalse(File(dir, "profile.json").exists())
    }
}
