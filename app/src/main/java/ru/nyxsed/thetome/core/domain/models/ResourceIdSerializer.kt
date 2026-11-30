package ru.nyxsed.thetome.core.domain.models

import android.annotation.SuppressLint
import android.content.res.Resources
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Stores an Android resource id as "type.entry_name".
 * Numeric ids are reassigned between builds, so they must never be persisted.
 * The format has no "/" because serialized roles are also passed inside navigation routes.
 */
object ResourceIdSerializer : KSerializer<Int> {

    private lateinit var resources: Resources
    private lateinit var packageName: String

    private val names = ConcurrentHashMap<Int, String>()
    private val ids = ConcurrentHashMap<String, Int>()

    fun init(resources: Resources, packageName: String) {
        this.resources = resources
        this.packageName = packageName
    }

    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("ResourceId", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Int) {
        // 0 means "no resource"
        val name = if (value == 0) "" else names.getOrPut(value) {
            "${resources.getResourceTypeName(value)}.${resources.getResourceEntryName(value)}"
        }
        encoder.encodeString(name)
    }

    @SuppressLint("DiscouragedApi")
    override fun deserialize(decoder: Decoder): Int {
        val name = decoder.decodeString()
        if (name.isEmpty()) return 0
        return ids.getOrPut(name) {
            val id = resources.getIdentifier(
                name.substringAfter('.'),
                name.substringBefore('.'),
                packageName
            )
            if (id == 0) throw SerializationException("Unknown resource: $name")
            id
        }
    }
}
