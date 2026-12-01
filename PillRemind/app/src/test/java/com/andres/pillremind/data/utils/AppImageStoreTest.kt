package com.andres.pillremind.data.utils

import android.content.Context
import com.andres.pillremind.ui.components.PHOTO_TEMP_DIR
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pruebas unitarias de [AppImageStore] para borrado de ficheros y limpieza de caché temporal.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AppImageStoreTest {

    private lateinit var tempRoot: File
    private lateinit var cacheDir: File
    private lateinit var filesDir: File
    private lateinit var store: AppImageStore

    @Before
    fun setUp() {
        tempRoot = Files.createTempDirectory("imagestore-test").toFile()
        cacheDir = File(tempRoot, "cache").apply { mkdirs() }
        filesDir = File(tempRoot, "files").apply { mkdirs() }
        val context = mockk<Context>()
        every { context.cacheDir } returns cacheDir
        every { context.filesDir } returns filesDir
        store = AppImageStore(
            context = context,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @After
    fun tearDown() {
        tempRoot.deleteRecursively()
    }

    @Test
    fun `cleanTempCache elimina solo archivos mas antiguos que maxAgeMillis`() = runTest {
        val photosDir = File(cacheDir, PHOTO_TEMP_DIR).apply { mkdirs() }
        val oldFile = File(photosDir, "crop_old.jpg").apply {
            writeText("old")
            setLastModified(System.currentTimeMillis() - 10_000L)
        }
        val recentFile = File(photosDir, "crop_recent.jpg").apply {
            writeText("recent")
            setLastModified(System.currentTimeMillis())
        }

        store.cleanTempCache(maxAgeMillis = 5_000L)

        assertFalse(oldFile.exists())
        assertTrue(recentFile.exists())
    }

    @Test
    fun `deleteAll borra rutas unicas e ignora nulos y blancos`() = runTest {
        val first = File(filesDir, "a.jpg").apply { writeText("a") }
        val second = File(filesDir, "b.jpg").apply { writeText("b") }

        store.deleteAll(listOf(first.absolutePath, null, "  ", first.absolutePath, second.absolutePath))

        assertFalse(first.exists())
        assertFalse(second.exists())
    }
}
