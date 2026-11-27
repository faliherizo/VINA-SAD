package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ce que l'appareil a calculé hors ligne doit être ce que le serveur recalcule (critère 6.8, ADR-0140).
 *
 * <p>Le serveur fait foi et recalcule toujours. Mais l'intervenante a vu, pendant la visite, la valeur de l'appareil —
 * un score, un âge, un seuil franchi — et a peut-être agi en conséquence. Si le serveur rend autre chose, enregistrer
 * en silence la valeur du serveur effacerait cette trace : la saisie est donc refusée au rejeu, et la synchronisation la
 * garde en conflit, avec ses réponses, pour qu'une personne la revoie. Les vecteurs de conformité communs rendent ce cas
 * exceptionnel; cette règle le rend visible quand il arrive.
 */
public final class ConcordanceDesCalculs {

    private static final Pattern CLE_REPETEE = Pattern.compile("^(.+)\\[([0-9]{1,3})]$");

    private ConcordanceDesCalculs() {
    }

    /**
     * @param annoncees les réponses reçues de l'appareil, valeurs calculées comprises
     * @param retenues  ce que le serveur a retenu après évaluation
     * @throws RegleMetierViolee à la première valeur calculée qui diffère
     */
    public static void exiger(VersionQuestionnaire version, Map<String, String> annoncees,
                              Map<String, String> retenues) {
        Set<String> cles = new TreeSet<>(annoncees.keySet());
        cles.addAll(retenues.keySet());
        for (String cle : cles) {
            if (!estUnCalcul(version, cle)) {
                continue;
            }
            String surLAppareil = Objects.toString(annoncees.get(cle), "").trim();
            String auServeur = retenues.getOrDefault(cle, "");
            if (!surLAppareil.equals(auServeur)) {
                throw new RegleMetierViolee("refus.domaine.questionnaire.calcul-different-sur-l-appareil",
                        "« {{cle}} » vaut « {{appareil}} » sur l'appareil et « {{serveur}} » au serveur : la saisie "
                                + "est gardée en conflit pour être revue.",
                        ParametreDeRefus.texte("cle", cle), ParametreDeRefus.texte("appareil", surLAppareil),
                        ParametreDeRefus.texte("serveur", auServeur));
            }
        }
    }

    private static boolean estUnCalcul(VersionQuestionnaire version, String cle) {
        Matcher repetee = CLE_REPETEE.matcher(cle);
        String base = repetee.matches() ? repetee.group(1) : cle;
        return version.question(base).map(question -> question.type() == TypeQuestion.CALCUL).orElse(false);
    }
}
