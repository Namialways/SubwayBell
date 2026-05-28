package com.subwaybell.core.data.repository

import android.content.Context
import com.subwaybell.core.data.json.SubwayBellArchive
import com.subwaybell.core.data.json.SubwayBellJsonCodec
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface DefaultArchiveReader {
    suspend fun readDefaultArchive(): String
}

class AssetDefaultArchiveReader @Inject constructor(
    @ApplicationContext private val context: Context,
) : DefaultArchiveReader {
    override suspend fun readDefaultArchive(): String =
        withContext(Dispatchers.IO) {
            context.assets.open(DEFAULT_ARCHIVE_ASSET)
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
        }

    private companion object {
        const val DEFAULT_ARCHIVE_ASSET = "default_subway_archive.json"
    }
}

interface DefaultArchiveImportGateway {
    suspend fun hasAnyLines(): Boolean
    suspend fun importArchive(archive: SubwayBellArchive)
}

class RepositoryDefaultArchiveImportGateway @Inject constructor(
    private val dataRepository: SubwayDataRepository,
    private val archiveRepository: SubwayArchiveRepository,
) : DefaultArchiveImportGateway {
    override suspend fun hasAnyLines(): Boolean = dataRepository.hasAnyLines()

    override suspend fun importArchive(archive: SubwayBellArchive) {
        archiveRepository.importArchive(archive)
    }
}

class DefaultArchiveInstaller(
    private val reader: DefaultArchiveReader,
    private val importGateway: DefaultArchiveImportGateway,
    private val settingsRepository: SettingsRepository,
    private val codec: SubwayBellJsonCodec = SubwayBellJsonCodec(),
) {
    suspend fun installIfEmpty(): Boolean {
        if (importGateway.hasAnyLines()) return false
        return importDefaultArchive()
    }

    suspend fun restoreDefaultArchive(): Boolean = importDefaultArchive()

    private suspend fun importDefaultArchive(): Boolean {
        val rawJson = reader.readDefaultArchive()
        val contentHash = rawJson.sha256()
        val archive = codec.decode(rawJson)

        importGateway.importArchive(archive)
        settingsRepository.markDefaultArchiveInstalled(contentHash)
        return true
    }

    private fun String.sha256(): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "", prefix = "sha256:") { byte ->
            "%02x".format(byte.toInt() and 0xff)
        }
    }
}
