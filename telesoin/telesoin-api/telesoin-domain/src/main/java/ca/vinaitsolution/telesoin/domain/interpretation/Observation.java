package ca.vinaitsolution.telesoin.domain.interpretation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Constat élémentaire d'une synthèse : ce qui a été lu, et sur quoi il s'appuie.
 *
 * <p>L'{@code appui} est obligatoire. C'est la règle qui distingue une aide à l'interprétation d'une
 * affirmation : « le poids augmente » n'est vérifiable par personne, « le poids passe de 71,2 à
 * 74,0 kg entre le 3 et le 9 août, six pesées » se recoupe avec le dossier en dix secondes. Sans
 * appui, l'intervenante devrait croire le modèle sur parole — c'est exactement ce qu'il ne faut pas.
 */
public record Observation(String sujet, String constat, String appui) {

    public Observation {
        if (estVide(sujet)) {
            throw new RegleMetierViolee("refus.domaine.interpretation.observation-nomme-quoi-porte",
                    "Une observation nomme ce sur quoi elle porte.");
        }
        if (estVide(constat)) {
            throw new RegleMetierViolee("refus.domaine.interpretation.observation-enonce-constat",
                    "Une observation énonce un constat.");
        }
        if (estVide(appui)) {
            throw new RegleMetierViolee("refus.domaine.interpretation.observation-cite-donnees-qui-fondent-sans-appui",
                    "Une observation cite les données qui la fondent : sans appui vérifiable, "
                            + "elle demande d'être crue plutôt que d'être recoupée.");
        }
        sujet = sujet.strip();
        constat = constat.strip();
        appui = appui.strip();
    }

    private static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }
}
