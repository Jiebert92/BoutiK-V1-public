package cm.multicommerce.client

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Encrypted crash checkpoint only. Never stores authentication secrets or session tokens. */
object SupplyCheckpoint {
    private const val ALIAS="boutik-supply-checkpoint-v1"
    private fun prefs(context: Context)=context.getSharedPreferences("supply-checkpoints-v1",Context.MODE_PRIVATE)
    @Synchronized private fun key(): SecretKey {
        val store=KeyStore.getInstance("AndroidKeyStore").apply {load(null)}
        (store.getKey(ALIAS,null) as? SecretKey)?.let {return it}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private fun scope(actor: LocalActor,kind: String)="${actor.store}:${actor.id}:$kind"
    @Synchronized fun save(context: Context,actor: LocalActor,kind: String,payload: String): Boolean = runCatching {
        require(kind in setOf("DIRECT","ORDER") && payload.length<=250000)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key())
        cipher.updateAAD(scope(actor,kind).toByteArray(Charsets.UTF_8))
        val sealed=cipher.iv+cipher.doFinal(payload.toByteArray(Charsets.UTF_8))
        prefs(context).edit().putString(scope(actor,kind),Base64.encodeToString(sealed,Base64.NO_WRAP)).commit()
    }.getOrDefault(false)
    @Synchronized fun read(context: Context,actor: LocalActor,kind: String): String? {
        val text=prefs(context).getString(scope(actor,kind),null) ?: return null
        val sealed=Base64.decode(text,Base64.NO_WRAP);require(sealed.size in 29..1100000)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,sealed.copyOfRange(0,12)))
        cipher.updateAAD(scope(actor,kind).toByteArray(Charsets.UTF_8))
        return String(cipher.doFinal(sealed.copyOfRange(12,sealed.size)),Charsets.UTF_8)
    }
    private fun proofFile(context: Context,actor: LocalActor,kind: String): android.util.AtomicFile {
        val digest=java.security.MessageDigest.getInstance("SHA-256").digest(scope(actor,kind).toByteArray(Charsets.UTF_8))
        val name=digest.joinToString(""){"%02x".format(it)}
        return android.util.AtomicFile(java.io.File(context.noBackupFilesDir,"supply-proof-$name"))
    }
    @Synchronized fun saveProof(context: Context,actor: LocalActor,kind: String,operation: String,proof: SupplyProofInput?) {
        val file=proofFile(context,actor,kind)
        if(proof==null){file.delete();return}
        GovernancePolicy.document(proof.bytes,proof.mime)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key())
        cipher.updateAAD("${scope(actor,kind)}:$operation:proof".toByteArray(Charsets.UTF_8))
        val raw=java.io.ByteArrayOutputStream()
        java.io.DataOutputStream(raw).use {it.writeUTF(proof.id);it.writeUTF(proof.name.take(256));it.writeUTF(proof.mime);it.write(proof.bytes)}
        val clear=raw.toByteArray()
        val encrypted=try {cipher.doFinal(clear)} finally {clear.fill(0)}
        val stream=file.startWrite()
        try {stream.write(cipher.iv);stream.write(encrypted);file.finishWrite(stream)} catch(e: Exception){file.failWrite(stream);throw e}
    }
    @Synchronized fun loadProof(context: Context,actor: LocalActor,kind: String,operation: String): SupplyProofInput? {
        val file=proofFile(context,actor,kind)
        if(!file.baseFile.exists())return null
        val b=file.readFully();require(b.size in 29..8_390_000)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,b.copyOfRange(0,12)))
        cipher.updateAAD("${scope(actor,kind)}:$operation:proof".toByteArray(Charsets.UTF_8))
        val raw=cipher.doFinal(b,12,b.size-12)
        return try {java.io.DataInputStream(raw.inputStream()).use {input ->
            val id=input.readUTF();val name=input.readUTF();val mime=input.readUTF();val data=input.readBytes()
            GovernancePolicy.document(data,mime);SupplyProofInput(id,name,mime,data)
        }} finally {raw.fill(0)}
    }
    @Synchronized fun clearProof(context: Context,actor: LocalActor,kind: String) {proofFile(context,actor,kind).delete()}
    @Synchronized fun clear(context: Context,actor: LocalActor,kind: String) {
        check(prefs(context).edit().remove(scope(actor,kind)).commit()) {"DRAFT_CHECKPOINT_CLEAR_FAILED"}
    }
}
