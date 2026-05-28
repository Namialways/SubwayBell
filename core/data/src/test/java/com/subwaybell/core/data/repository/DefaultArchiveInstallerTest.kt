package com.subwaybell.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.subwaybell.core.data.json.SubwayBellArchive
import com.subwaybell.core.data.json.SubwayBellJsonCodec
import com.subwaybell.core.data.json.validArchive
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultArchiveInstallerTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val codec = SubwayBellJsonCodec()

    @Test
    fun installIfEmptyImportsBundledArchiveAndMarksHash() = runTest {
        val rawJson = codec.encode(validArchive())
        val gateway = FakeDefaultArchiveImportGateway(hasLines = false)
        val settingsRepository = settingsRepository("install.preferences_pb", backgroundScope)
        val installer = DefaultArchiveInstaller(
            reader = FakeDefaultArchiveReader(rawJson),
            importGateway = gateway,
            settingsRepository = settingsRepository,
            codec = codec,
        )

        val installed = installer.installIfEmpty()

        assertTrue(installed)
        assertEquals(listOf(validArchive()), gateway.importedArchives)
        assertTrue(settingsRepository.installedDefaultArchiveHash.first()?.startsWith("sha256:") == true)
    }

    @Test
    fun installIfEmptySkipsWhenLocalDataExists() = runTest {
        val gateway = FakeDefaultArchiveImportGateway(hasLines = true)
        val settingsRepository = settingsRepository("skip.preferences_pb", backgroundScope)
        val installer = DefaultArchiveInstaller(
            reader = FakeDefaultArchiveReader(codec.encode(validArchive())),
            importGateway = gateway,
            settingsRepository = settingsRepository,
            codec = codec,
        )

        val installed = installer.installIfEmpty()

        assertFalse(installed)
        assertEquals(emptyList<SubwayBellArchive>(), gateway.importedArchives)
        assertEquals(null, settingsRepository.installedDefaultArchiveHash.first())
    }

    @Test
    fun restoreDefaultArchiveImportsEvenWhenLocalDataExists() = runTest {
        val gateway = FakeDefaultArchiveImportGateway(hasLines = true)
        val settingsRepository = settingsRepository("restore.preferences_pb", backgroundScope)
        val installer = DefaultArchiveInstaller(
            reader = FakeDefaultArchiveReader(codec.encode(validArchive())),
            importGateway = gateway,
            settingsRepository = settingsRepository,
            codec = codec,
        )

        val restored = installer.restoreDefaultArchive()

        assertTrue(restored)
        assertEquals(listOf(validArchive()), gateway.importedArchives)
        assertTrue(settingsRepository.installedDefaultArchiveHash.first()?.startsWith("sha256:") == true)
    }

    @Test
    fun failedImportDoesNotMarkArchiveInstalled() = runTest {
        val gateway = FakeDefaultArchiveImportGateway(hasLines = false, failOnImport = true)
        val settingsRepository = settingsRepository("fail.preferences_pb", backgroundScope)
        val installer = DefaultArchiveInstaller(
            reader = FakeDefaultArchiveReader(codec.encode(validArchive())),
            importGateway = gateway,
            settingsRepository = settingsRepository,
            codec = codec,
        )

        val result = runCatching { installer.installIfEmpty() }

        assertTrue(result.isFailure)
        assertEquals(null, settingsRepository.installedDefaultArchiveHash.first())
    }

    private fun settingsRepository(fileName: String, scope: CoroutineScope): SettingsRepository =
        SettingsRepository(dataStore(temporaryFolder.newFile(fileName), scope))

    private fun dataStore(file: File, scope: CoroutineScope): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
}

private class FakeDefaultArchiveReader(
    private val rawJson: String,
) : DefaultArchiveReader {
    override suspend fun readDefaultArchive(): String = rawJson
}

private class FakeDefaultArchiveImportGateway(
    private val hasLines: Boolean,
    private val failOnImport: Boolean = false,
) : DefaultArchiveImportGateway {
    val importedArchives = mutableListOf<SubwayBellArchive>()

    override suspend fun hasAnyLines(): Boolean = hasLines

    override suspend fun importArchive(archive: SubwayBellArchive) {
        if (failOnImport) error("import failed")
        importedArchives += archive
    }
}
