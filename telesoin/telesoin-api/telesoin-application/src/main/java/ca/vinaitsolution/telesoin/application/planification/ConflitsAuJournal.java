package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueConflit;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Ce que l'entrée de journal d'une assignation dit de ses conflits (US-585, ADR-0184) : pour chacun, l'intervenant,
 * la nature et la gravité — jamais le détail, qui peut nommer une consigne de sécurité, ni le motif, consigné sur le
 * participant. Le journal porte déjà qui et quand; ceci dit quoi.
 */
final class ConflitsAuJournal {

    private ConflitsAuJournal() {
    }

    /** « Titre : inf.a COMPETENCE_MANQUANTE (BLOCAGE), … », tronqué à la longueur d'une précision; rien sans conflit. */
    static String precision(String titre, List<VueConflit> conflits) {
        if (conflits.isEmpty()) {
            return null;
        }
        String texte = titre + " : " + conflits.stream()
                .map(conflit -> conflit.intervenant() + " " + conflit.nature() + " (" + conflit.gravite() + ")")
                .collect(Collectors.joining(", "));
        return texte.length() <= EntreeJournal.PRECISION_MAXIMALE ? texte
                : texte.substring(0, EntreeJournal.PRECISION_MAXIMALE - 1) + "…";
    }

    /** Le titre selon ce qu'on a accepté : une dérogation dès qu'un conflit bloquant a été levé. */
    static String titreDesAcceptes(List<VueConflit> acceptes) {
        return acceptes.stream().anyMatch(conflit -> "BLOCAGE".equals(conflit.gravite()))
                ? "Dérogation, conflits levés" : "Avertissements acceptés";
    }
}
