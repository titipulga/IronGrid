package com.irongrid.app.data.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

enum class ExecutionCategory(val label: String) {
    GRIP_TYPE("Griffart"),
    GRIP_WIDTH("Griffweite"),
    ANGLE("Bank-/Sitzwinkel"),
    STANCE("Standbreite"),
    TOES("Fußstellung"),
    KNEE("Knieposition"),
}

/** One way to perform an exercise. Enum names are persisted, labels are only for display. */
enum class ExecutionOption(val category: ExecutionCategory, val label: String, val shortLabel: String = label) {
    OVERHAND(ExecutionCategory.GRIP_TYPE, "Obergriff"),
    NEUTRAL_GRIP(ExecutionCategory.GRIP_TYPE, "Neutral"),
    UNDERHAND(ExecutionCategory.GRIP_TYPE, "Untergriff"),
    GRIP_CLOSE(ExecutionCategory.GRIP_WIDTH, "Eng"),
    GRIP_NORMAL(ExecutionCategory.GRIP_WIDTH, "Normal"),
    GRIP_WIDE(ExecutionCategory.GRIP_WIDTH, "Breit"),
    FLAT(ExecutionCategory.ANGLE, "Flach"),
    INCLINE(ExecutionCategory.ANGLE, "Schräg"),
    DECLINE(ExecutionCategory.ANGLE, "Negativ"),
    STANCE_CLOSE(ExecutionCategory.STANCE, "Eng", "Stand eng"),
    STANCE_NORMAL(ExecutionCategory.STANCE, "Normal", "Stand normal"),
    STANCE_WIDE(ExecutionCategory.STANCE, "Breit", "Stand breit"),
    TOES_NEUTRAL(ExecutionCategory.TOES, "Neutral", "Füße neutral"),
    TOES_OUT(ExecutionCategory.TOES, "Zehen nach außen", "Zehen außen"),
    TOES_IN(ExecutionCategory.TOES, "Zehen nach innen", "Zehen innen"),
    KNEE_STRAIGHT(ExecutionCategory.KNEE, "Gestreckt (Stehend)", "Knie gestreckt"),
    KNEE_BENT(ExecutionCategory.KNEE, "Gebeugt (Sitzend)", "Knie gebeugt");

    companion object {
        fun fromNameOrNull(name: String): ExecutionOption? = entries.firstOrNull { it.name == name }
    }
}

/** Chosen grip, stance and angle. A category without an option means "as usual for this exercise". */
@Serializable(with = ExecutionConfigSerializer::class)
class ExecutionConfig private constructor(val options: List<ExecutionOption>) {
    val isEmpty: Boolean get() = options.isEmpty()

    operator fun get(category: ExecutionCategory): ExecutionOption? = options.firstOrNull { it.category == category }

    operator fun plus(option: ExecutionOption): ExecutionConfig =
        of(options.filter { it.category != option.category } + option)

    operator fun minus(category: ExecutionCategory): ExecutionConfig = of(options.filter { it.category != category })

    override fun equals(other: Any?): Boolean = other is ExecutionConfig && other.options == options
    override fun hashCode(): Int = options.hashCode()
    override fun toString(): String = options.joinToString(",") { it.name }

    companion object {
        val DEFAULT = ExecutionConfig(emptyList())

        /** At most one option per category, in a fixed order. */
        fun of(options: Collection<ExecutionOption>): ExecutionConfig =
            ExecutionConfig(options.distinctBy { it.category }.sorted())

        fun of(vararg options: ExecutionOption): ExecutionConfig = of(options.toList())

        /** Reads what [toString] wrote. Unknown names are skipped. */
        fun parse(text: String): ExecutionConfig = of(text.split(',').mapNotNull(ExecutionOption::fromNameOrNull))
    }
}

/** A plain list of names, unknown ones are skipped so that a backup never fails because of them. */
object ExecutionConfigSerializer : KSerializer<ExecutionConfig> {
    private val names = ListSerializer(String.serializer())
    override val descriptor = names.descriptor
    override fun serialize(encoder: Encoder, value: ExecutionConfig) = names.serialize(encoder, value.options.map { it.name })
    override fun deserialize(decoder: Decoder): ExecutionConfig =
        ExecutionConfig.of(names.deserialize(decoder).mapNotNull(ExecutionOption::fromNameOrNull))
}

/** Pause per rep in the stretched and in the contracted position. Null or 0 means none. */
enum class HoldKind(val label: String, val maxSeconds: Int) {
    STRETCH("Dehnung", 4),
    CONTRACTION("Kontraktion", 3);

    /** "2 s", the last step of the stretch is open-ended. */
    fun seconds(value: Int): String = when {
        value <= 0 -> "Aus"
        this == STRETCH && value >= maxSeconds -> "$maxSeconds+ s"
        else -> "$value s"
    }

    /** "2 s Dehnung", null without a pause. */
    fun summary(value: Int?): String? = value?.takeIf { it > 0 }?.let { "${seconds(it)} $label" }
}

/** Grip, stance, angle and pauses together, as they are edited and shown. Null means "not set". */
data class Execution(
    val config: ExecutionConfig? = null,
    val stretchHoldSec: Int? = null,
    val contractionHoldSec: Int? = null,
) {
    fun hold(kind: HoldKind): Int? = if (kind == HoldKind.STRETCH) stretchHoldSec else contractionHoldSec

    fun withHold(kind: HoldKind, seconds: Int?): Execution =
        if (kind == HoldKind.STRETCH) copy(stretchHoldSec = seconds) else copy(contractionHoldSec = seconds)

    /** Chooses an option. Choosing it again returns to the usual execution. */
    fun toggled(option: ExecutionOption): Execution {
        val current = config ?: ExecutionConfig.DEFAULT
        return copy(config = if (current[option.category] == option) current - option.category else current + option)
    }

    /** What applies to a set whose own values are this and whose exercise uses [fallback]. */
    fun orElse(fallback: Execution): Execution = Execution(
        config ?: fallback.config,
        stretchHoldSec ?: fallback.stretchHoldSec,
        contractionHoldSec ?: fallback.contractionHoldSec,
    )

    /** "2 s Dehnung", empty without any pause. */
    val holdTags: List<String> get() = HoldKind.entries.mapNotNull { it.summary(hold(it)) }
}
