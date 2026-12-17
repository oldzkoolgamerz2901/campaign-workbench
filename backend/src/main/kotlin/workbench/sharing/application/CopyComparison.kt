package workbench.sharing.application

import workbench.platform.api.*
import workbench.preparation.api.PreparedCard
import workbench.preparation.api.PreparedImageIdentity
import workbench.sharing.api.SharedCardContent
import workbench.sharing.api.SharedCopyStatus
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.MessageDigest

internal fun comparableFingerprint(content: SharedCardContent, front: PreparedImageIdentity?, details: PreparedImageIdentity?): String? =
    if (listOfNotNull(front, details).all { it.derivatives.keys.containsAll(ImageVariant.entries) })
        fingerprint(content, front, details) else null

private val sha256 = Regex("[0-9a-f]{64}")

internal fun ActiveCopy.compare(content: SharedCardContent, front: Boolean, details: Boolean, reviewed: String?): SharedCopyStatus = when {
    content != visible || front != artwork || details != detailsImage -> SharedCopyStatus.OUTDATED
    !front && !details -> SharedCopyStatus.CURRENT
    reviewed == null || reviewedFingerprint?.matches(sha256) != true -> SharedCopyStatus.UNKNOWN
    reviewed == reviewedFingerprint -> SharedCopyStatus.CURRENT
    else -> SharedCopyStatus.OUTDATED
}

internal fun fingerprint(source: PreparedCard): String {
    fun identity(image: ProcessedImage?) = image?.let {
        PreparedImageIdentity(it.metadata.hash, it.derivatives.associate { derivative -> derivative.variant to derivative.content.sha256 })
    }
    return fingerprint(source.visible.sharedContent(), identity(source.artwork), identity(source.detailsImage))
}

internal fun fingerprint(v: SharedCardContent, artwork: PreparedImageIdentity?, details: PreparedImageIdentity?): String {
    val bytes = ByteArrayOutputStream()
    DataOutputStream(bytes).use { out ->
        fun field(value: String) { val b=value.toByteArray(Charsets.UTF_8); out.writeInt(b.size); out.write(b) }
        field(if (v.stats != null) "shared-card-4" else if (details != null) "shared-card-3" else if (v.quote.isEmpty()) "shared-card-1" else "shared-card-2"); field(v.title); field(v.type); field(v.summary); out.writeInt(v.tags.size)
        v.tags.forEach(::field); field(v.backText)
        if (v.quote.isNotEmpty() || v.stats != null) field(v.quote)
        v.stats?.let { s ->
            listOf(s.subtitle, s.ac, s.hp, s.speed, s.initiative, s.cr, s.skills, s.vulnerabilities,
                s.resistances, s.immunities, s.gear, s.senses, s.languages).forEach(::field)
            out.writeInt(s.abilities.size)
            s.abilities.toSortedMap().forEach { (key, a) -> field(key); field(a.score); field(a.modifier); field(a.save) }
            out.writeInt(s.sections.size)
            s.sections.forEach { section ->
                field(section.title); out.writeInt(section.entries.size)
                section.entries.forEach { e ->
                    field(e.name); field(e.text); out.writeBoolean(e.spellcasting != null)
                    e.spellcasting?.let { field(it.ability); field(it.dc); field(it.spells) }
                }
            }
        }
        field(artwork?.hash.orEmpty())
        artwork?.derivatives?.entries?.sortedBy { it.key.name }?.forEach { field(it.key.name); field(it.value) }
        details?.let { image ->
            field(image.hash)
            image.derivatives.entries.sortedBy { it.key.name }.forEach { field(it.key.name); field(it.value) }
        }
    }
    return MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray()).joinToString("") { "%02x".format(it) }
}
