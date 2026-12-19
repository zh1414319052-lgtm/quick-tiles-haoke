package com.flxholle.quicktiles.updates

object HaokeUpdateModels {
    enum class Availability {
        NONE,
        WITHDRAWN,
        CURRENT,
        INCOMPATIBLE,
        AVAILABLE,
    }

    enum class ResultKind {
        UPDATE_AVAILABLE,
        UP_TO_DATE,
        CHANNEL_NOT_READY,
        INCOMPATIBLE,
        SUPPRESSED,
        SKIPPED,
        FAILED,
    }

    data class Config(
        val softwareId: String,
        val applicationId: String,
        val platform: String,
        val channel: String,
        val certificateSha256: String,
        val publicKeys: Map<String, String>,
    ) {
        fun identityMap(): Map<String, Any> {
            val map = LinkedHashMap<String, Any>()
            map["kind"] = "android"
            map["certificateSha256"] = certificateSha256
            return map
        }
    }

    data class Device(
        val versionCode: Long,
        val architecture: String,
        val osVersion: String,
    )

    data class Checkpoint(
        val revision: Long,
        val digest: String,
        val maxVersionCode: Long,
    )

    data class Release(
        val releaseId: String,
        val softwareId: String,
        val versionCode: Long,
        val versionName: String,
        val publishedAt: String,
        val notesZh: String,
        val notesEn: String,
        val pageUrl: String,
        val distribution: String,
        val sha256: String,
        val sizeBytes: Long,
        val minOS: String,
        val architectures: List<String>,
        val actionUrl: String,
    )

    data class VerificationResult(
        val revision: Long,
        val issuedAtMs: Long,
        val expiresAtMs: Long,
        val status: String,
        val availability: Availability,
        val release: Release?,
        val checkpoint: Checkpoint,
    )

    data class CheckResult(
        val kind: ResultKind,
        val release: Release? = null,
        val errorCode: String? = null,
    )

    class HaokeUpdateError(val code: String) : RuntimeException(code)
}
