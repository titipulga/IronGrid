package com.irongrid.app.data.model

/**
 * The detail level below [MuscleGroup]. Enum names are persisted, labels are only for display.
 *
 * [parent] is the group whose weekly sets a region belongs to. The middle and lower trapezius count
 * as upper back, because that is where rows have always been booked. The serratus has no group of
 * its own and only shows up in the detail view.
 */
enum class SubMuscle(val label: String, val shortLabel: String, val parent: MuscleGroup?) {
    UPPER_CHEST("Obere Brust", "Oben", MuscleGroup.CHEST),
    MID_CHEST("Mittlere Brust", "Mitte", MuscleGroup.CHEST),
    LOWER_CHEST("Untere Brust", "Unten", MuscleGroup.CHEST),
    SERRATUS("Serratus anterior", "Serratus", null),
    FRONT_DELT("Vordere Schulter", "Vorne", MuscleGroup.FRONT_DELT),
    SIDE_DELT("Seitliche Schulter", "Seite", MuscleGroup.SIDE_DELT),
    REAR_DELT("Hintere Schulter", "Hinten", MuscleGroup.REAR_DELT),
    UPPER_TRAP("Oberer Trapez", "Oben", MuscleGroup.TRAPS),
    MID_TRAP("Mittlerer Trapez", "Mitte", MuscleGroup.UPPER_BACK),
    LOWER_TRAP("Unterer Trapez", "Unten", MuscleGroup.UPPER_BACK),
    LATS("Latissimus", "Lat", MuscleGroup.LATS),
    TERES_MAJOR("Teres Major", "Teres", MuscleGroup.LATS),
    RHOMBOIDS("Oberer Rücken (Rhomboiden)", "Oberer Rücken", MuscleGroup.UPPER_BACK),
    LOWER_BACK("Unterer Rücken / Rückenstrecker", "Unterer Rücken", MuscleGroup.LOWER_BACK),
    BICEPS_LONG("Langer Bizepskopf", "Lang", MuscleGroup.BICEPS),
    BICEPS_SHORT("Kurzer Bizepskopf", "Kurz", MuscleGroup.BICEPS),
    BRACHIALIS("Brachialis", "Brachialis", MuscleGroup.BICEPS),
    TRICEPS_LONG("Langer Trizepskopf", "Lang", MuscleGroup.TRICEPS),
    TRICEPS_LATERAL("Lateraler Trizepskopf", "Lateral", MuscleGroup.TRICEPS),
    TRICEPS_MEDIAL("Medialer Trizepskopf", "Medial", MuscleGroup.TRICEPS),
    FOREARM_FLEXORS("Unterarmbeuger", "Beuger", MuscleGroup.FOREARMS),
    FOREARM_EXTENSORS("Unterarmstrecker", "Strecker", MuscleGroup.FOREARMS),
    RECTUS_ABDOMINIS("Gerader Bauch", "Gerade", MuscleGroup.ABS),
    OBLIQUES("Seitliche Bauchmuskeln (Obliques)", "Seitlich", MuscleGroup.ABS),
    GLUTE_MAX("Gluteus Maximus", "Maximus", MuscleGroup.GLUTES),
    GLUTE_MED("Gluteus Medius", "Medius", MuscleGroup.GLUTES),
    RECTUS_FEMORIS("Rectus Femoris", "Rectus", MuscleGroup.QUADS),
    VASTUS_LATERALIS("Äußerer Quad (Vastus Lateralis)", "Außen", MuscleGroup.QUADS),
    VASTUS_MEDIALIS("Innerer Quad (Vastus Medialis)", "Innen", MuscleGroup.QUADS),
    HAMSTRINGS_OUTER("Äußerer Beinbeuger", "Außen", MuscleGroup.HAMSTRINGS),
    HAMSTRINGS_INNER("Innerer Beinbeuger", "Innen", MuscleGroup.HAMSTRINGS),
    ADDUCTORS("Adduktoren", "Adduktoren", MuscleGroup.ADDUCTORS),
    ABDUCTORS("Abduktoren", "Abduktoren", MuscleGroup.ABDUCTORS),
    CALF_INNER("Innerer Wadenkopf (Med. Gastroc.)", "Innen", MuscleGroup.CALVES),
    CALF_OUTER("Äußerer Wadenkopf (Lat. Gastroc.)", "Außen", MuscleGroup.CALVES),
    SOLEUS("Soleus (tief)", "Soleus", MuscleGroup.CALVES);

    /** Without the explanation in brackets, for lists of several muscles. */
    val listLabel: String get() = label.substringBefore(" (").substringBefore(" / ")

    companion object {
        fun fromNameOrNull(name: String): SubMuscle? = entries.firstOrNull { it.name == name }
    }
}

/** Sub-regions that are compared with each other, for example the three heads of the triceps. */
enum class MuscleFamily(val label: String, val region: BodyRegion, val muscles: List<SubMuscle>) {
    CHEST("Brust", BodyRegion.CHEST, listOf(SubMuscle.UPPER_CHEST, SubMuscle.MID_CHEST, SubMuscle.LOWER_CHEST)),
    SHOULDERS("Schultern", BodyRegion.SHOULDERS, listOf(SubMuscle.FRONT_DELT, SubMuscle.SIDE_DELT, SubMuscle.REAR_DELT)),
    BACK("Rücken", BodyRegion.BACK, listOf(SubMuscle.LATS, SubMuscle.TERES_MAJOR, SubMuscle.RHOMBOIDS, SubMuscle.LOWER_BACK)),
    TRAPS("Trapez / Nacken", BodyRegion.BACK, listOf(SubMuscle.UPPER_TRAP, SubMuscle.MID_TRAP, SubMuscle.LOWER_TRAP)),
    BICEPS("Bizeps", BodyRegion.ARMS, listOf(SubMuscle.BICEPS_LONG, SubMuscle.BICEPS_SHORT, SubMuscle.BRACHIALIS)),
    TRICEPS("Trizeps", BodyRegion.ARMS, listOf(SubMuscle.TRICEPS_LONG, SubMuscle.TRICEPS_LATERAL, SubMuscle.TRICEPS_MEDIAL)),
    FOREARMS("Unterarme", BodyRegion.ARMS, listOf(SubMuscle.FOREARM_FLEXORS, SubMuscle.FOREARM_EXTENSORS)),
    ABS("Bauch", BodyRegion.CORE, listOf(SubMuscle.RECTUS_ABDOMINIS, SubMuscle.OBLIQUES)),
    SERRATUS("Rumpf-Seite", BodyRegion.CORE, listOf(SubMuscle.SERRATUS)),
    QUADS("Quads", BodyRegion.LEGS, listOf(SubMuscle.RECTUS_FEMORIS, SubMuscle.VASTUS_LATERALIS, SubMuscle.VASTUS_MEDIALIS)),
    HAMSTRINGS("Beinbeuger", BodyRegion.LEGS, listOf(SubMuscle.HAMSTRINGS_OUTER, SubMuscle.HAMSTRINGS_INNER)),
    GLUTES("Glutes", BodyRegion.LEGS, listOf(SubMuscle.GLUTE_MAX, SubMuscle.GLUTE_MED)),
    HIPS("Hüfte", BodyRegion.LEGS, listOf(SubMuscle.ADDUCTORS, SubMuscle.ABDUCTORS)),
    CALVES("Waden", BodyRegion.CALVES, listOf(SubMuscle.CALF_INNER, SubMuscle.CALF_OUTER, SubMuscle.SOLEUS));

    companion object {
        fun of(muscle: SubMuscle): MuscleFamily = entries.first { muscle in it.muscles }
        fun of(group: MuscleGroup): MuscleFamily = entries.first { family -> family.muscles.any { it.parent == group } }
    }
}

/** What a tap on the figure opens. */
enum class BodyRegion(val label: String) {
    CHEST("Brust"),
    SHOULDERS("Schultern"),
    BACK("Rücken"),
    ARMS("Arme"),
    CORE("Bauch & Rumpf"),
    LEGS("Beine"),
    CALVES("Waden");

    val families: List<MuscleFamily> get() = MuscleFamily.entries.filter { it.region == this }
}
