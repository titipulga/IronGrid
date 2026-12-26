package com.irongrid.app.data.model

/** All tracked muscle groups. Enum names are persisted, labels are only for display. */
enum class MuscleGroup(val label: String) {
    CHEST("Brust"),
    FRONT_DELT("Vordere Schulter"),
    SIDE_DELT("Seitliche Schulter"),
    REAR_DELT("Hintere Schulter"),
    TRAPS("Nacken / Trapez"),
    LATS("Latissimus"),
    UPPER_BACK("Oberer Rücken"),
    LOWER_BACK("Unterer Rücken"),
    BICEPS("Bizeps"),
    TRICEPS("Trizeps"),
    FOREARMS("Unterarme"),
    ABS("Bauch"),
    GLUTES("Glutes"),
    QUADS("Quads"),
    HAMSTRINGS("Beinbeuger"),
    ADDUCTORS("Adduktoren"),
    ABDUCTORS("Abduktoren"),
    CALVES("Waden");

    companion object {
        fun fromNameOrNull(name: String): MuscleGroup? = entries.firstOrNull { it.name == name }
    }
}

enum class EquipmentType(val label: String) {
    PIN_LOADED("Steckgewicht"),
    PLATE_LOADED("Plate-Loaded"),
    BARBELL("Langhantel"),
    DUMBBELL("Kurzhantel"),
    CABLE("Kabelzug"),
    BODYWEIGHT("Körpergewicht");

    /** Weight comes from a stack, so a gym pin / add-on plate can be hung onto it. */
    val hasStack: Boolean get() = this == PIN_LOADED || this == CABLE

    /** Weight comes from discs that are loaded onto a bar or a sleeve. */
    val usesPlates: Boolean get() = this == PLATE_LOADED || this == BARBELL

    /** Levers or pulleys stand between the weight and the lifter. */
    val isMachine: Boolean get() = this == PIN_LOADED || this == PLATE_LOADED || this == CABLE
}

/** The names are persisted: [ISOLATION] dates from v1.0 and means that an exercise has no pattern. */
enum class MovementPattern(val label: String, val isMajor: Boolean) {
    HORIZONTAL_PRESS("Horizontales Drücken", true),
    VERTICAL_PRESS("Vertikales Drücken", true),
    HORIZONTAL_PULL("Horizontales Ziehen", true),
    VERTICAL_PULL("Vertikales Ziehen", true),
    QUAD_DOMINANT("Kniedominant", true),
    HIP_HINGE("Hüftdominant", true),
    ISOLATION("Keines", false);

    companion object {
        /** Order for selection, "Keines" first. */
        val choices: List<MovementPattern> = listOf(ISOLATION) + entries.filter { it.isMajor }
    }
}

enum class SetType(val label: String, val badge: String) {
    WORKING("Arbeitssatz", ""),
    WARMUP("Aufwärmsatz", "W"),
    DROP("Dropsatz", "D");

    fun next(): SetType = entries[(ordinal + 1) % entries.size]
}

enum class Sex(val label: String) {
    UNSPECIFIED("Keine Angabe"),
    MALE("Männlich"),
    FEMALE("Weiblich"),
}

enum class IntensityDisplay(val label: String) { RIR("RIR"), RPE("RPE") }
