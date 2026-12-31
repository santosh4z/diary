package com.example.privatediary

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.SecureRandom
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object Crypto {
    private val rng = SecureRandom()

    fun randomBytes(n: Int): ByteArray = ByteArray(n).also { rng.nextBytes(it) }

    fun deriveKey(pass: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pass, salt, 310_000, 256)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun encrypt(key: ByteArray, plain: ByteArray): ByteArray {
        val iv = randomBytes(12)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        return iv + c.doFinal(plain)
    }

    fun decrypt(key: ByteArray, data: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, data, 0, 12))
        return c.doFinal(data, 12, data.size - 12)
    }
}

data class Entry(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val body: String = "",
    val tags: List<String> = emptyList(),
    val collection: String = "",
    val mood: String = "",
    val favourite: Boolean = false,
    val pinned: Boolean = false,
    val trashed: Boolean = false,
    val revealAt: Long = 0L,
    val created: Long = System.currentTimeMillis(),
    val updated: Long = created,
    val weather: String = "",
    val place: String = "",
    val rating: Int = 0
) {
    fun toJson(): String = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("body", body)
        put("tags", JSONArray(tags))
        put("collection", collection)
        put("mood", mood)
        put("favourite", favourite)
        put("pinned", pinned)
        put("trashed", trashed)
        put("revealAt", revealAt)
        put("created", created)
        put("updated", updated)
        put("weather", weather)
        put("place", place)
        put("rating", rating)
    }.toString()

    companion object {
        fun fromJson(s: String): Entry {
            val o = JSONObject(s)
            val t = o.optJSONArray("tags")
            val tagList = List(t?.length() ?: 0) { i -> t!!.getString(i) }
            return Entry(
                id = o.getString("id"),
                title = o.optString("title"),
                body = o.optString("body"),
                tags = tagList,
                collection = o.optString("collection"),
                mood = o.optString("mood"),
                favourite = o.optBoolean("favourite"),
                pinned = o.optBoolean("pinned"),
                trashed = o.optBoolean("trashed"),
                revealAt = o.optLong("revealAt"),
                created = o.getLong("created"),
                updated = o.optLong("updated"),
                weather = o.optString("weather"),
                place = o.optString("place"),
                rating = o.optInt("rating")
            )
        }
    }
}

class Vault(private val dir: File) {
    private var key: ByteArray? = null
    private val checkFile get() = File(dir, "check.bin")

    fun isSetUp(): Boolean = checkFile.exists()

    fun setup(pass: CharArray) {
        dir.mkdirs()
        val salt = Crypto.randomBytes(16)
        val k = Crypto.deriveKey(pass, salt)
        writeAtomic(checkFile, salt + Crypto.encrypt(k, "OK".toByteArray()))
        key = k
    }

    fun unlock(pass: CharArray): Boolean {
        return try {
            val raw = checkFile.readBytes()
            val salt = raw.copyOfRange(0, 16)
            val k = Crypto.deriveKey(pass, salt)
            val ok = String(Crypto.decrypt(k, raw.copyOfRange(16, raw.size))) == "OK"
            if (ok) key = k
            ok
        } catch (e: Exception) {
            false
        }
    }

    fun lock() {
        key?.fill(0)
        key = null
    }

    fun loadAll(): List<Entry> {
        val k = key ?: return emptyList()
        val files = dir.listFiles { f -> f.name.endsWith(".enc") } ?: return emptyList()
        return files.mapNotNull {
            try {
                Entry.fromJson(String(Crypto.decrypt(k, it.readBytes()), Charsets.UTF_8))
            } catch (e: Exception) {
                null
            }
        }
    }

    fun save(e: Entry) {
        val k = key ?: return
        dir.mkdirs()
        writeAtomic(File(dir, e.id + ".enc"), Crypto.encrypt(k, e.toJson().toByteArray(Charsets.UTF_8)))
    }

    fun delete(id: String) {
        File(dir, "$id.enc").delete()
    }

    fun saveBlob(name: String, text: String) {
        val k = key ?: return
        dir.mkdirs()
        writeAtomic(File(dir, name), Crypto.encrypt(k, text.toByteArray(Charsets.UTF_8)))
    }

    fun loadBlob(name: String): String? {
        val k = key ?: return null
        val f = File(dir, name)
        if (!f.exists()) return null
        return try {
            String(Crypto.decrypt(k, f.readBytes()), Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }

    /** Re-encrypts everything into a new folder, then swaps folders. Safe if interrupted (see recover). */
    fun changePassphrase(oldPass: CharArray, newPass: CharArray): Boolean {
        try {
            if (!unlock(oldPass)) return false
            val k = key ?: return false
            val parent = dir.parentFile ?: return false
            val tmp = File(parent, dir.name + "_new")
            val old = File(parent, dir.name + "_old")
            tmp.deleteRecursively()
            old.deleteRecursively()
            tmp.mkdirs()
            val salt = Crypto.randomBytes(16)
            val nk = Crypto.deriveKey(newPass, salt)
            dir.listFiles()?.forEach { f ->
                if (f.isFile && f.name != "check.bin" && !f.name.endsWith(".tmp")) {
                    val plain = Crypto.decrypt(k, f.readBytes())
                    FileOutputStream(File(tmp, f.name)).use {
                        it.write(Crypto.encrypt(nk, plain))
                        it.fd.sync()
                    }
                }
            }
            FileOutputStream(File(tmp, "check.bin")).use {
                it.write(salt + Crypto.encrypt(nk, "OK".toByteArray()))
                it.fd.sync()
            }
            if (!dir.renameTo(old)) return false
            if (!tmp.renameTo(dir)) {
                old.renameTo(dir)
                return false
            }
            old.deleteRecursively()
            key = nk
            return true
        } catch (e: Exception) {
            return false
        }
    }

    private fun writeAtomic(target: File, data: ByteArray) {
        val tmp = File(dir, target.name + ".tmp")
        FileOutputStream(tmp).use {
            it.write(data)
            it.fd.sync()
        }
        Files.move(
            tmp.toPath(), target.toPath(),
            StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE
        )
    }

    companion object {
        /** Call at startup: finishes or cleans up an interrupted passphrase change. */
        fun recover(dir: File) {
            val parent = dir.parentFile ?: return
            val tmp = File(parent, dir.name + "_new")
            val old = File(parent, dir.name + "_old")
            if (!dir.exists()) {
                if (tmp.exists() && File(tmp, "check.bin").exists()) {
                    tmp.renameTo(dir)
                } else if (old.exists()) {
                    old.renameTo(dir)
                }
            }
            if (dir.exists()) {
                tmp.deleteRecursively()
                old.deleteRecursively()
            }
        }
    }
}

object Backup {
    /** Files are already encrypted on disk, so the zip is an encrypted backup. */
    fun write(root: File, out: OutputStream) {
        ZipOutputStream(out).use { zip ->
            root.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.forEach { f ->
                zip.putNextEntry(ZipEntry(f.relativeTo(root).path.replace('\\', '/')))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    fun restore(root: File, input: InputStream, tmpDir: File): Boolean {
        tmpDir.deleteRecursively()
        tmpDir.mkdirs()
        val base = tmpDir.canonicalFile
        ZipInputStream(input).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                if (!e.isDirectory) {
                    val out = File(base, e.name).canonicalFile
                    if (!out.path.startsWith(base.path + File.separator)) {
                        throw SecurityException("Invalid file path in backup")
                    }
                    out.parentFile?.mkdirs()
                    out.outputStream().use { zip.copyTo(it) }
                }
                e = zip.nextEntry
            }
        }
        if (!File(base, "main/check.bin").exists()) {
            tmpDir.deleteRecursively()
            return false
        }
        // Keep the current diary until the restored one is safely in place.
        val old = previous(root)
        old.deleteRecursively()
        if (root.exists() && !root.renameTo(old)) return false
        if (!base.renameTo(root)) {
            old.renameTo(root)
            return false
        }
        old.deleteRecursively()
        return true
    }

    private fun previous(root: File) = File(root.parentFile, root.name + "_previous")

    /** Call at startup: brings the old diary back if a restore was interrupted. */
    fun recover(root: File) {
        val old = previous(root)
        if (!root.exists() && old.exists()) old.renameTo(root)
    }
}
