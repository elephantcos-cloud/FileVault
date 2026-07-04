package com.shohan.filevault.crypto

import java.io.DataInputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Handles AES-256-GCM encryption/decryption for the custom .slk vault format.
 *
 * File layout:
 *   [4 bytes]  magic header "SLK1"
 *   [16 bytes] PBKDF2 salt (random, unique per file)
 *   [12 bytes] GCM IV / nonce (random, unique per file)
 *   [N bytes]  AES-256-GCM ciphertext (includes a 16-byte auth tag at the end)
 *
 * Renaming the extension does nothing here — the bytes above are what protect
 * the file, not the name. Without the correct password, deriveKey() produces
 * the wrong key and the GCM tag check fails before any plaintext is released.
 */
object CryptoManager {

    private const val MAGIC = "SLK1"
    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val PBKDF2_ITERATIONS = 150_000
    private const val KEY_LENGTH_BITS = 256
    private const val BUFFER_SIZE = 8 * 1024

    private fun deriveKey(password: CharArray, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(keyBytes, "AES")
    }

    /**
     * Encrypts [input] into [output] using [password]. Streams the data, so
     * large files (videos, archives) don't need to fit in memory at once.
     */
    fun encrypt(input: InputStream, output: OutputStream, password: CharArray) {
        val random = SecureRandom()
        val salt = ByteArray(SALT_SIZE).also { random.nextBytes(it) }
        val iv = ByteArray(IV_SIZE).also { random.nextBytes(it) }

        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))

        output.write(MAGIC.toByteArray(Charsets.US_ASCII))
        output.write(salt)
        output.write(iv)

        CipherOutputStream(output, cipher).use { cos ->
            input.copyTo(cos, BUFFER_SIZE)
        }
    }

    /**
     * Decrypts [input] into [output] using [password].
     *
     * @throws IllegalArgumentException if the input isn't a valid .slk file
     * @throws SecurityException if the password is wrong (GCM tag check failed)
     */
    fun decrypt(input: InputStream, output: OutputStream, password: CharArray) {
        val dataIn = DataInputStream(input)

        val magicBytes = ByteArray(4)
        val salt = ByteArray(SALT_SIZE)
        val iv = ByteArray(IV_SIZE)
        try {
            dataIn.readFully(magicBytes)
            if (String(magicBytes, Charsets.US_ASCII) != MAGIC) {
                throw IllegalArgumentException("INVALID_FORMAT")
            }
            dataIn.readFully(salt)
            dataIn.readFully(iv)
        } catch (e: EOFException) {
            throw IllegalArgumentException("INVALID_FORMAT")
        }

        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        try {
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            CipherInputStream(dataIn, cipher).use { cis ->
                cis.copyTo(output, BUFFER_SIZE)
            }
        } catch (e: Exception) {
            throw SecurityException("WRONG_PASSWORD")
        }
    }
}
