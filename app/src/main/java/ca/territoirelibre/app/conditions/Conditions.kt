package ca.territoirelibre.app.conditions

/** Le nom est enregistré sur l'appareil : ne pas le changer. */
enum class ReponseConditions { ACCEPTEES, REFUSEES }

/** À augmenter seulement si le sens du texte change : tous les utilisateurs devront alors répondre de nouveau. */
const val VERSION_CONDITIONS = 1

/** Réponse enregistrée, ou nul si l'utilisateur n'a pas encore répondu à la version actuelle du texte. */
internal fun reponseEnregistree(nom: String?, version: Int?): ReponseConditions? =
    ReponseConditions.entries.find { it.name == nom }.takeIf { version == VERSION_CONDITIONS }
