package ca.vinaitsolution.telesoin.domain.evaluation;

import ca.vinaitsolution.telesoin.domain.cles.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.function.Consumer;

/**
 * Port d'extraction des jeux de données.
 *
 * <p>Le parcours est <strong>en flux</strong> (décision AD-13) : l'implémentation appelle le
 * consommateur ligne à ligne au fil de la lecture, sans jamais constituer de collection intermédiaire.
 * Une extraction de deux millions de mesures assemblée en mémoire avant envoi épuiserait le tas —
 * au moment précis où l'équipe d'évaluation en a besoin.
 *
 * <p>Chaque ligne est une liste de valeurs textuelles, alignée sur {@link JeuDeDonnees#entetes()}.
 * Le port ignore donc le format de sortie : CSV, JSON ou autre relèvent de l'adaptateur web.
 */
public interface DepotExtraction {

    /**
     * @param sel le sel sous lequel chaque usager est pseudonymisé; sa version accompagne le pseudonyme (ADR-0101)
     */
    void parcourir(ContexteAutorisation contexte, JeuDeDonnees jeu, PeriodeExtraction periode, SelDePseudonymisation sel,
                   Consumer<List<String>> consommateur);
}
