package com.sleepmind.database.backup

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.sleepmind.core.model.SleepJournalEntry
import com.sleepmind.core.model.SleepSession
import com.sleepmind.core.util.TimeUtils
import com.sleepmind.database.SleepMindDatabase
import java.io.File
import java.io.FileOutputStream
import java.security.SecureRandom
import java.time.LocalDate
import java.time.ZoneId
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Handles local CSV, JSON, PDF sleep report export, plus local & password-encrypted backup/restore.
 */
class DatabaseBackupManager(private val context: Context) {

    private fun exportDir(): File = File(context.cacheDir, "sleepmind_exports").apply { mkdirs() }

    fun exportSessionsCsv(sessions: List<SleepSession>, zoneId: ZoneId = ZoneId.systemDefault()): File {
        val file = File(exportDir(), "sleepmind_export_${LocalDate.now()}.csv")
        val sb = StringBuilder()
        sb.appendLine("date,bedtime,sleep_onset,wake_up,time_in_bed_min,estimated_sleep_min,confidence_pct,interruptions,source,user_corrected,note")
        for (s in sessions.sortedBy { it.dateIso }) {
            val noteSafe = s.note.replace("\"", "'").replace("\n", " ")
            sb.appendLine(
                "${s.dateIso}," +
                    "${TimeUtils.formatClockTime(s.bedtimeEpochMs, zoneId)}," +
                    "${TimeUtils.formatClockTime(s.estimatedSleepOnsetEpochMs, zoneId)}," +
                    "${TimeUtils.formatClockTime(s.wakeUpEpochMs, zoneId)}," +
                    "${s.timeInBedMinutes}," +
                    "${s.estimatedSleepMinutes}," +
                    "${s.confidenceScore}," +
                    "${s.interruptions.size}," +
                    "${s.source.name}," +
                    "${s.isUserCorrected}," +
                    "\"$noteSafe\""
            )
        }
        file.writeText(sb.toString())
        return file
    }

    fun exportSessionsJson(
        sessions: List<SleepSession>,
        journals: List<SleepJournalEntry>
    ): File {
        val file = File(exportDir(), "sleepmind_export_${LocalDate.now()}.json")
        val sb = StringBuilder()
        sb.appendLine("{")
        sb.appendLine("  \"app\": \"SleepMind\",")
        sb.appendLine("  \"exportedDate\": \"${LocalDate.now()}\",")
        sb.appendLine("  \"sessions\": [")
        sessions.forEachIndexed { i, s ->
            val comma = if (i < sessions.lastIndex) "," else ""
            sb.appendLine(
                "    {\"dateIso\":\"${s.dateIso}\",\"bedtimeEpochMs\":${s.bedtimeEpochMs}," +
                    "\"wakeUpEpochMs\":${s.wakeUpEpochMs},\"timeInBedMinutes\":${s.timeInBedMinutes}," +
                    "\"estimatedSleepMinutes\":${s.estimatedSleepMinutes},\"confidenceScore\":${s.confidenceScore}," +
                    "\"interruptions\":${s.interruptions.size},\"source\":\"${s.source.name}\"}$comma"
            )
        }
        sb.appendLine("  ],")
        sb.appendLine("  \"journals\": [")
        journals.forEachIndexed { i, j ->
            val comma = if (i < journals.lastIndex) "," else ""
            sb.appendLine(
                "    {\"dateIso\":\"${j.dateIso}\",\"restedRating\":${j.restedRating}," +
                    "\"overallQualityRating\":${j.overallQualityRating},\"skipped\":${j.skipped}}$comma"
            )
        }
        sb.appendLine("  ]")
        sb.appendLine("}")
        file.writeText(sb.toString())
        return file
    }

    fun exportPdfReport(sessions: List<SleepSession>, zoneId: ZoneId = ZoneId.systemDefault()): File {
        val file = File(exportDir(), "sleepmind_report_${LocalDate.now()}.pdf")
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint().apply { textSize = 20f; isFakeBoldText = true; isAntiAlias = true }
        val headerPaint = Paint().apply { textSize = 12f; isFakeBoldText = true; isAntiAlias = true }
        val bodyPaint = Paint().apply { textSize = 10f; isAntiAlias = true }

        var y = 50f
        canvas.drawText("SleepMind Personal Sleep Report", 40f, y, titlePaint)
        y += 22f
        canvas.drawText("Generated: ${LocalDate.now()}  |  Sessions included: ${sessions.size}", 40f, y, bodyPaint)
        y += 18f
        canvas.drawText("Disclaimer: Passive estimates are habit-tracking metrics, not a medical diagnosis.", 40f, y, bodyPaint)
        y += 30f

        canvas.drawText("Date        Bedtime     Wake-Up     Est. Sleep   Conf.   Int.   Source", 40f, y, headerPaint)
        y += 18f

        for (s in sessions.sortedByDescending { it.dateIso }.take(30)) {
            if (y > 800f) break
            val line = String.format(
                "%-11s %-11s %-11s %-12s %3d%%    %-6d %s",
                s.dateIso,
                TimeUtils.formatClockTime(s.bedtimeEpochMs, zoneId),
                TimeUtils.formatClockTime(s.wakeUpEpochMs, zoneId),
                TimeUtils.formatDuration(s.estimatedSleepMinutes),
                s.confidenceScore,
                s.interruptions.size,
                s.source.name.take(14)
            )
            canvas.drawText(line, 40f, y, bodyPaint)
            y += 16f
        }

        doc.finishPage(page)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    /**
     * Creates a local copy of the encrypted SQLCipher database file, optionally wrapped with a user password
     * (PBKDF2-HMAC-SHA256 + AES-256-GCM) for portable encrypted cloud/local backup.
     */
    fun createLocalDatabaseBackup(optionalPassphrase: String? = null): Result<File> = runCatching {
        val dbFile = context.getDatabasePath(SleepMindDatabase.DB_NAME)
        if (!dbFile.exists()) error("Database file not yet created.")
        val rawBytes = dbFile.readBytes()
        if (optionalPassphrase.isNullOrBlank()) {
            val out = File(exportDir(), "sleepmind_backup_${LocalDate.now()}.db")
            out.writeBytes(rawBytes)
            out
        } else {
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val key = deriveAesKey(optionalPassphrase, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val encrypted = cipher.doFinal(rawBytes)
            val out = File(exportDir(), "sleepmind_backup_${LocalDate.now()}.smbak")
            FileOutputStream(out).use { fos ->
                fos.write(salt) // 16 bytes
                fos.write(cipher.iv) // 12 bytes
                fos.write(encrypted)
            }
            out
        }
    }

    fun restoreDatabaseBackup(backupFile: File, optionalPassphrase: String? = null): Result<Unit> = runCatching {
        val payload = backupFile.readBytes()
        val restoredBytes = if (backupFile.name.endsWith(".smbak")) {
            require(!optionalPassphrase.isNullOrBlank()) { "Passphrase required for encrypted .smbak backup." }
            val salt = payload.copyOfRange(0, 16)
            val iv = payload.copyOfRange(16, 28)
            val ciphertext = payload.copyOfRange(28, payload.size)
            val key = deriveAesKey(optionalPassphrase, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            cipher.doFinal(ciphertext)
        } else {
            payload
        }
        val dbFile = context.getDatabasePath(SleepMindDatabase.DB_NAME)
        dbFile.writeBytes(restoredBytes)
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 65_536, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }
}
