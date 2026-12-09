package com.andres.pillremind.data.repository

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import com.andres.pillremind.data.local.update.UpdatePreferences
import com.andres.pillremind.data.remote.GitHubUpdateDataSource
import com.andres.pillremind.data.remote.TelemetryPingDataSource
import com.andres.pillremind.domain.model.UpdateInfo
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de la caché y del tratamiento de errores del repositorio.
 */
class UpdateRepositoryImplTest {

    private val context = mockk<Context>(relaxed = true)
    private val dataSource = mockk<GitHubUpdateDataSource>()
    private val telemetryPingDataSource = mockk<TelemetryPingDataSource>(relaxed = true)
    private val preferences = mockk<UpdatePreferences>(relaxed = true)

    private val info = UpdateInfo(
        versionCode = 42,
        versionName = "1.2.0",
        minimumVersionCode = 30,
        apkUrl = "https://github.com/arodriguezvaz/PillRemind/releases/download/v1.2.0/PillRemind-1.2.0.apk",
        releaseUrl = "https://github.com/arodriguezvaz/PillRemind/releases/tag/v1.2.0",
    )

    @Test
    fun `guarda la informacion cuando la consulta funciona`() = runBlocking {
        coEvery { dataSource.fetchLatest() } returns info
        coEvery { preferences.saveCheck(info, any()) } just Runs

        val result = repository().refresh()

        assertTrue(result.isSuccess)
        coVerify(exactly = 1) { preferences.saveCheck(info, any()) }
        coVerify(exactly = 0) { preferences.saveLastCheckAt(any()) }
    }

    @Test
    fun `guarda la marca temporal cuando la consulta falla`() = runBlocking {
        coEvery { dataSource.fetchLatest() } throws IOException("sin red")
        coEvery { preferences.saveLastCheckAt(any()) } just Runs

        val result = repository().refresh()

        assertTrue(result.isFailure)
        coVerify(exactly = 1) { preferences.saveLastCheckAt(any()) }
        coVerify(exactly = 0) { preferences.saveCheck(any(), any()) }
    }

    @Test
    fun `no envia ping en builds debuggable`() = runBlocking {
        stubAppInfo(isDebuggable = true)
        coEvery { dataSource.fetchLatest() } returns info
        coEvery { preferences.saveCheck(info, any()) } just Runs

        val result = repository().refresh()

        assertTrue(result.isSuccess)
        coVerify(exactly = 0) { telemetryPingDataSource.sendPing(any(), any(), any()) }
    }

    @Test
    fun `envia ping en builds release`() = runBlocking {
        stubAppInfo(isDebuggable = false, versionCode = 42L, versionName = "1.2.0")
        coEvery { preferences.getOrCreateInstallId() } returns "install-uuid"
        coEvery { dataSource.fetchLatest() } returns info
        coEvery { preferences.saveCheck(info, any()) } just Runs

        val result = repository().refresh()

        assertTrue(result.isSuccess)
        coVerify(exactly = 1) {
            telemetryPingDataSource.sendPing("install-uuid", 42L, "1.2.0")
        }
    }

    @Test
    fun `un fallo del ping no rompe la comprobacion de actualizaciones`() = runBlocking {
        stubAppInfo(isDebuggable = false, versionCode = 42L, versionName = "1.2.0")
        coEvery { preferences.getOrCreateInstallId() } returns "install-uuid"
        coEvery { telemetryPingDataSource.sendPing(any(), any(), any()) } throws IOException("timeout")
        coEvery { dataSource.fetchLatest() } returns info
        coEvery { preferences.saveCheck(info, any()) } just Runs

        val result = repository().refresh()

        assertTrue(result.isSuccess)
        coVerify(exactly = 1) { preferences.saveCheck(info, any()) }
    }

    private fun stubAppInfo(
        isDebuggable: Boolean,
        versionCode: Long = 1L,
        versionName: String = "1.0.0",
    ) {
        val appInfo = ApplicationInfo().apply {
            flags = if (isDebuggable) ApplicationInfo.FLAG_DEBUGGABLE else 0
        }
        @Suppress("DEPRECATION")
        val packageInfo = PackageInfo().apply {
            this.versionCode = versionCode.toInt()
            this.versionName = versionName
        }
        val packageManager = mockk<PackageManager>()
        every { context.applicationInfo } returns appInfo
        every { context.packageName } returns "com.andres.pillremind"
        every { context.packageManager } returns packageManager
        @Suppress("DEPRECATION")
        every { packageManager.getPackageInfo("com.andres.pillremind", 0) } returns packageInfo
    }

    private fun repository() = UpdateRepositoryImpl(
        dataSource = dataSource,
        telemetryPingDataSource = telemetryPingDataSource,
        preferences = preferences,
        context = context,
    )
}
