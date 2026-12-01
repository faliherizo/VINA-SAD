package ca.vinaitsolution.telesoin.domain.interpretation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;

/**
 * Suite proposée à une observation : quoi faire, et dans quel délai.
 *
 * <p>Le délai est obligatoire. « Contacter l'usager » sans échéance se range mentalement à côté de
 * « quand j'aurai le temps » ; c'est ainsi qu'une file d'attente se forme sans que personne ne
 * décide. Le délai proposé n'engage personne — c'est l'intervenante qui statue — mais il rend la
 * proposition discutable, donc utilisable.
 *
 * <p>Une recommandation ne crée jamais de tâche par elle-même : elle est <em>proposée</em>. La
 * conversion en tâche est un acte humain, tracé au nom de qui l'a posé (décision AD-30).
 */
public record Recommandation(String libelle, Duration delaiPropose, String justification) {

    /** Au-delà, ce n'est plus une suite à donner mais une orientation générale de suivi. */
    private static final Duration DELAI_MAXIMAL = Duration.ofDays(30);

    public Recommandation {
        if (libelle == null || libelle.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.interpretation.recommandation-enonce-faire",
                    "Une recommandation énonce ce qu'il y a à faire.");
        }
        if (justification == null || justification.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.interpretation.recommandation-dit-quelle-observation-repond-sans-cela",
                    "Une recommandation dit à quelle observation elle répond : sans cela, elle "
                            + "n'est pas rattachable au dossier.");
        }
        if (delaiPropose == null || delaiPropose.isNegative() || delaiPropose.isZero()) {
            throw new RegleMetierViolee("refus.domaine.interpretation.recommandation-propose-delai-strictement-positif",
                    "Une recommandation propose un délai strictement positif.");
        }
        if (delaiPropose.compareTo(DELAI_MAXIMAL) > 0) {
            throw new RegleMetierViolee("refus.domaine.interpretation.delai-plus-trente-jours-releve-suite-donner",
                    "Un délai de plus de trente jours ne relève pas d'une suite à donner.");
        }
        libelle = libelle.strip();
        justification = justification.strip();
    }

    /** Délai exprimé en heures, forme utilisée par les vues et par la conversion en tâche. */
    public long delaiEnHeures() {
        return Math.max(1, delaiPropose.toHours());
    }
}
