package com.expensetracker.data.security

import com.expensetracker.data.local.entity.CategoryEntity
import com.expensetracker.data.local.entity.MoneySectionEntity
import com.expensetracker.data.local.entity.MoneySectionEntryEntity
import com.expensetracker.data.local.entity.TransactionEntity
import com.expensetracker.data.repository.ExpenseRepository
import com.google.crypto.tink.subtle.AesGcmJce
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Exports and restores encrypted `.enc` backups using PBKDF2WithHmacSHA256
 * key derivation and Google Tink AES-256-GCM authenticated encryption.
 */
@Singleton
class EncryptedBackupManager @Inject constructor(
    private val repository: ExpenseRepository
) {
    suspend fun exportBackup(outputStream: OutputStream, password: String) {
        require(password.length >= 6) { "Password must be at least 6 characters" }

        val categories = repository.getAllCategoriesOnce()
        val transactions = repository.getAllTransactionsOnce()
        val sections = repository.getAllSectionsOnce()
        val sectionEntries = repository.getAllSectionEntriesOnce()

        val json = JSONObject().apply {
            put("version", 2)
            put("exportedAt", System.currentTimeMillis())
            put("categories", JSONArray().apply {
                categories.forEach { cat ->
                    put(JSONObject().apply {
                        put("id", cat.id)
                        put("name", cat.name)
                        put("type", cat.type)
                        put("colorHex", cat.colorHex)
                    })
                }
            })
            put("transactions", JSONArray().apply {
                transactions.forEach { tx ->
                    put(JSONObject().apply {
                        put("id", tx.id)
                        put("type", tx.type)
                        put("amountMinor", tx.amountMinor)
                        put("categoryId", tx.categoryId)
                        put("timestamp", tx.timestamp)
                        put("paymentMode", tx.paymentMode)
                        put("note", tx.note ?: JSONObject.NULL)
                    })
                }
            })
            put("moneySections", JSONArray().apply {
                sections.forEach { sec ->
                    put(JSONObject().apply {
                        put("id", sec.id)
                        put("name", sec.name)
                        put("kind", sec.kind)
                        put("isDefault", sec.isDefault)
                        put("createdAt", sec.createdAt)
                    })
                }
            })
            put("moneySectionEntries", JSONArray().apply {
                sectionEntries.forEach { entry ->
                    put(JSONObject().apply {
                        put("id", entry.id)
                        put("sectionId", entry.sectionId)
                        put("title", entry.title)
                        put("amountMinor", entry.amountMinor)
                        put("note", entry.note ?: JSONObject.NULL)
                        put("timestamp", entry.timestamp)
                        put("isSettled", entry.isSettled)
                        put("linkedTransactionId", entry.linkedTransactionId ?: JSONObject.NULL)
                    })
                }
            })
        }

        val plaintext = json.toString().toByteArray(Charsets.UTF_8)
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val derivedKey = deriveKey(password, salt)

        try {
            val aead = AesGcmJce(derivedKey)
            val ciphertext = aead.encrypt(plaintext, ASSOCIATED_DATA)

            val buffer = ByteArrayOutputStream()
            buffer.write(MAGIC_HEADER)
            buffer.write(FORMAT_VERSION.toInt())
            buffer.write(salt)
            buffer.write(ciphertext)

            outputStream.use { out ->
                out.write(buffer.toByteArray())
                out.flush()
            }
        } finally {
            derivedKey.fill(0)
        }
    }

    suspend fun restoreBackup(inputStream: InputStream, password: String): Int {
        require(password.isNotEmpty()) { "Password is required" }

        val rawBytes = inputStream.use { it.readBytes() }
        val minSize = MAGIC_HEADER.size + 1 + SALT_BYTES + 16
        require(rawBytes.size >= minSize) { "Invalid backup file" }

        val magic = rawBytes.copyOfRange(0, MAGIC_HEADER.size)
        require(magic.contentEquals(MAGIC_HEADER)) { "Unrecognized backup file format" }

        val version = rawBytes[MAGIC_HEADER.size]
        require(version == FORMAT_VERSION) { "Unsupported backup version" }

        val saltStart = MAGIC_HEADER.size + 1
        val saltEnd = saltStart + SALT_BYTES
        val salt = rawBytes.copyOfRange(saltStart, saltEnd)
        val ciphertext = rawBytes.copyOfRange(saltEnd, rawBytes.size)

        val derivedKey = deriveKey(password, salt)
        val plaintext = try {
            val aead = AesGcmJce(derivedKey)
            aead.decrypt(ciphertext, ASSOCIATED_DATA)
        } finally {
            derivedKey.fill(0)
        }

        val json = JSONObject(String(plaintext, Charsets.UTF_8))
        val catArray = json.getJSONArray("categories")
        val categories = buildList {
            for (i in 0 until catArray.length()) {
                val obj = catArray.getJSONObject(i)
                add(
                    CategoryEntity(
                        id = obj.getLong("id"),
                        name = obj.getString("name"),
                        type = obj.getString("type"),
                        colorHex = obj.getString("colorHex")
                    )
                )
            }
        }

        val txArray = json.getJSONArray("transactions")
        val transactions = buildList {
            for (i in 0 until txArray.length()) {
                val obj = txArray.getJSONObject(i)
                add(
                    TransactionEntity(
                        id = obj.getLong("id"),
                        type = obj.getString("type"),
                        amountMinor = obj.getLong("amountMinor"),
                        categoryId = obj.getLong("categoryId"),
                        timestamp = obj.getLong("timestamp"),
                        paymentMode = obj.getString("paymentMode"),
                        note = if (obj.isNull("note")) null else obj.getString("note")
                    )
                )
            }
        }

        val sections = buildList {
            val secArray = json.optJSONArray("moneySections")
            if (secArray != null) {
                for (i in 0 until secArray.length()) {
                    val obj = secArray.getJSONObject(i)
                    add(
                        MoneySectionEntity(
                            id = obj.getLong("id"),
                            name = obj.getString("name"),
                            kind = obj.getString("kind"),
                            isDefault = obj.optBoolean("isDefault", false),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }

        val sectionEntries = buildList {
            val entryArray = json.optJSONArray("moneySectionEntries")
            if (entryArray != null) {
                for (i in 0 until entryArray.length()) {
                    val obj = entryArray.getJSONObject(i)
                    add(
                        MoneySectionEntryEntity(
                            id = obj.getLong("id"),
                            sectionId = obj.getLong("sectionId"),
                            title = obj.getString("title"),
                            amountMinor = obj.getLong("amountMinor"),
                            note = if (obj.isNull("note")) null else obj.getString("note"),
                            timestamp = obj.getLong("timestamp"),
                            isSettled = obj.optBoolean("isSettled", false),
                            linkedTransactionId = if (obj.isNull("linkedTransactionId")) null else obj.optLong("linkedTransactionId")
                        )
                    )
                }
            }
        }

        repository.replaceAllData(categories, transactions, sections, sectionEntries)
        return transactions.size
    }

    private fun deriveKey(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
        }
    }

    companion object {
        private val MAGIC_HEADER = "ETBK".toByteArray(Charsets.US_ASCII)
        private const val FORMAT_VERSION: Byte = 1
        private const val SALT_BYTES = 16
        private const val PBKDF2_ITERATIONS = 120_000
        private const val KEY_LENGTH_BITS = 256
        private val ASSOCIATED_DATA = "ExpenseTrackerBackupV1".toByteArray(Charsets.UTF_8)
    }
}
