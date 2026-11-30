package com.shunyx.os.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.shunyx.os.domain.model.PinHashRecord
import com.shunyx.os.domain.model.SecurityPolicy
import com.shunyx.os.domain.model.SecuritySettings
import com.shunyx.os.domain.security.SecureCredentialRepository
import com.shunyx.os.domain.security.SecurityPolicyManager
import java.io.File
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * AndroidKeyStore-backed AES-256-GCM encrypted security vault stored in app-private filesDir.
 * Stores only salted PBKDF2-HMAC-SHA256 verification hashes, salts, and lockout metadata —
 * never plaintext PINs and never in normal DataStore preferences.
 */
class AndroidKeystoreCredentialRepository(
    context: Context
) : SecureCredentialRepository {

    private val vaultFile = File(context.applicationContext.filesDir, VAULT_FILE_NAME)
    private val mutex = Mutex()
    private val policyManager = SecurityPolicyManager()

    private val _securitySettingsFlow = MutableStateFlow(SecuritySettings())
    override val securitySettingsFlow: StateFlow<SecuritySettings> = _securitySettingsFlow.asStateFlow()

    @Volatile
    private var cachedVault: VaultState? = null

    suspend fun initialize() {
        mutex.withLock {
            val state = loadVaultLocked()
            _securitySettingsFlow.value = state.settings
        }
    }

    override suspend fun getMasterPinRecord(): PinHashRecord? = mutex.withLock {
        loadVaultLocked().masterRecord
    }

    override suspend fun saveMasterPinRecord(record: PinHashRecord) = mutex.withLock {
        val current = loadVaultLocked()
        val updatedSettings = current.settings.copy(masterPinConfigured = true)
        val next = current.copy(masterRecord = record, settings = updatedSettings)
        saveVaultLocked(next)
        _securitySettingsFlow.value = updatedSettings
    }

    override suspend fun clearMasterPinRecord() = mutex.withLock {
        val current = loadVaultLocked()
        val updatedSettings = current.settings.copy(masterPinConfigured = false)
        val next = current.copy(masterRecord = null, settings = updatedSettings)
        saveVaultLocked(next)
        _securitySettingsFlow.value = updatedSettings
    }

    override suspend fun getAppPinRecord(packageName: String): PinHashRecord? = mutex.withLock {
        loadVaultLocked().appRecords[packageName]
    }

    override suspend fun saveAppPinRecord(packageName: String, record: PinHashRecord) = mutex.withLock {
        val current = loadVaultLocked()
        val nextMap = current.appRecords.toMutableMap().apply { put(packageName, record) }
        saveVaultLocked(current.copy(appRecords = nextMap))
    }

    override suspend fun removeAppPinRecord(packageName: String) = mutex.withLock {
        val current = loadVaultLocked()
        if (!current.appRecords.containsKey(packageName)) return@withLock
        val nextMap = current.appRecords.toMutableMap().apply { remove(packageName) }
        saveVaultLocked(current.copy(appRecords = nextMap))
    }

    override suspend fun clearAllAppPinRecords() = mutex.withLock {
        val current = loadVaultLocked()
        saveVaultLocked(current.copy(appRecords = emptyMap()))
    }

    override suspend fun updatePolicy(policy: SecurityPolicy) = mutex.withLock {
        val current = loadVaultLocked()
        val updatedSettings = current.settings.copy(policy = policy)
        saveVaultLocked(current.copy(settings = updatedSettings))
        _securitySettingsFlow.value = updatedSettings
    }

    override suspend fun getRemainingCooldownSeconds(packageName: String, nowMillis: Long): Long =
        mutex.withLock {
            val record = loadVaultLocked().appRecords[packageName] ?: return@withLock 0L
            policyManager.remainingLockoutSeconds(record, nowMillis)
        }

    private suspend fun loadVaultLocked(): VaultState = withContext(Dispatchers.IO) {
        cachedVault?.let { return@withContext it }
        if (!vaultFile.exists()) {
            return@withContext VaultState().also { cachedVault = it }
        }
        val state = runCatching {
            val bytes = vaultFile.readBytes()
            val plain = decrypt(bytes)
            decodeVault(String(plain, Charsets.UTF_8))
        }.getOrElse {
            VaultState()
        }
        cachedVault = state
        state
    }

    private suspend fun saveVaultLocked(state: VaultState) = withContext(Dispatchers.IO) {
        val json = encodeVault(state)
        val encrypted = encrypt(json.toByteArray(Charsets.UTF_8))
        val tempFile = File(vaultFile.parentFile, "$VAULT_FILE_NAME.tmp")
        tempFile.writeBytes(encrypted)
        if (!tempFile.renameTo(vaultFile)) {
            vaultFile.writeBytes(encrypted)
            tempFile.delete()
        }
        cachedVault = state
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plainBytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plainBytes)
        return ByteBuffer.allocate(4 + iv.size + cipherText.size)
            .putInt(iv.size)
            .put(iv)
            .put(cipherText)
            .array()
    }

    private fun decrypt(payload: ByteArray): ByteArray {
        val buffer = ByteBuffer.wrap(payload)
        val ivSize = buffer.int
        require(ivSize in 12..32) { "Invalid IV size" }
        val iv = ByteArray(ivSize)
        buffer.get(iv)
        val cipherText = ByteArray(buffer.remaining())
        buffer.get(cipherText)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(cipherText)
    }

    private fun encodeVault(state: VaultState): String {
        val root = JSONObject()
        root.put("version", state.settings.configurationVersion)
        root.put("securityEnabled", state.settings.securityEnabled)
        root.put("masterConfigured", state.masterRecord != null)
        root.put(
            "policy",
            JSONObject().apply {
                put("maxAttempts", state.settings.policy.maxAttemptsBeforeCooldown)
                put("baseCooldownSec", state.settings.policy.baseCooldownSeconds)
                put("maxCooldownSec", state.settings.policy.maxCooldownSeconds)
                put("sessionTimeoutSec", state.settings.policy.sessionTimeoutSeconds)
                put("minPinLength", state.settings.policy.minPinLength)
                put("maxPinLength", state.settings.policy.maxPinLength)
            }
        )
        state.masterRecord?.let { root.put("master", encodeRecord(it)) }
        val appsJson = JSONObject()
        state.appRecords.forEach { (pkg, record) ->
            appsJson.put(pkg, encodeRecord(record))
        }
        root.put("apps", appsJson)
        return root.toString()
    }

    private fun decodeVault(raw: String): VaultState {
        val root = JSONObject(raw)
        val policyJson = root.optJSONObject("policy")
        val policy = if (policyJson != null) {
            SecurityPolicy(
                maxAttemptsBeforeCooldown = policyJson.optInt("maxAttempts", 5),
                baseCooldownSeconds = policyJson.optInt("baseCooldownSec", 30),
                maxCooldownSeconds = policyJson.optInt("maxCooldownSec", 900),
                sessionTimeoutSeconds = policyJson.optInt("sessionTimeoutSec", 120),
                minPinLength = policyJson.optInt("minPinLength", 4),
                maxPinLength = policyJson.optInt("maxPinLength", 8)
            )
        } else {
            SecurityPolicy()
        }
        val master = root.optJSONObject("master")?.let { decodeRecord(it) }
        val appsJson = root.optJSONObject("apps") ?: JSONObject()
        val apps = buildMap {
            val keys = appsJson.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                appsJson.optJSONObject(pkg)?.let { put(pkg, decodeRecord(it)) }
            }
        }
        val settings = SecuritySettings(
            masterPinConfigured = master != null,
            securityEnabled = root.optBoolean("securityEnabled", true),
            policy = policy,
            configurationVersion = root.optInt("version", 1)
        )
        return VaultState(
            settings = settings,
            masterRecord = master,
            appRecords = apps
        )
    }

    private fun encodeRecord(record: PinHashRecord): JSONObject =
        JSONObject().apply {
            put("hash", record.hashBase64)
            put("salt", record.saltBase64)
            put("iter", record.iterations)
            put("alg", record.algorithm)
            put("fails", record.failedAttempts)
            put("lockUntil", record.lockoutUntilMillis)
            put("updatedAt", record.updatedAtMillis)
        }

    private fun decodeRecord(json: JSONObject): PinHashRecord =
        PinHashRecord(
            hashBase64 = json.optString("hash"),
            saltBase64 = json.optString("salt"),
            iterations = json.optInt("iter", 120_000),
            algorithm = json.optString("alg", "PBKDF2WithHmacSHA256"),
            failedAttempts = json.optInt("fails", 0),
            lockoutUntilMillis = json.optLong("lockUntil", 0L),
            updatedAtMillis = json.optLong("updatedAt", 0L)
        )

    private data class VaultState(
        val settings: SecuritySettings = SecuritySettings(),
        val masterRecord: PinHashRecord? = null,
        val appRecords: Map<String, PinHashRecord> = emptyMap()
    )

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "shunyx_vault_master_key"
        private const val VAULT_FILE_NAME = "shunyx_security_vault.enc"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
