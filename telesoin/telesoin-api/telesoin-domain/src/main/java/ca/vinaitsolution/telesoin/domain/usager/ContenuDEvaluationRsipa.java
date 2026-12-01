package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Ce qu'une évaluation du RSIPA apporte au dossier (addenda 1, Q13; ADR-0177) : le jour de l'évaluation OEMC, le
 * profil ISO-SMAF et, s'ils sont exportés, le score SMAF, la nature et le numéro de l'évaluation et son sommaire. Tout
 * est reçu tel que le RSIPA l'a calculé ou saisi; rien n'est recalculé.
 *
 * @param evalueeLe le jour de l'évaluation OEMC
 */
public record ContenuDEvaluationRsipa(LocalDate evalueeLe, ProfilIsoSmaf profil, Optional<ScoreSmaf> score,
                                      Precisions precisions) {

    public ContenuDEvaluationRsipa {
        if (evalueeLe == null || profil == null) {
            throw new RegleMetierViolee("refus.domaine.usager.evaluation-rsipa-datee-et-profilee",
                    "Une évaluation du RSIPA porte son jour et son profil ISO-SMAF.");
        }
        score = score == null ? Optional.empty() : score;
        precisions = precisions == null ? Precisions.aucune() : precisions;
    }

    /**
     * Ce que le RSIPA dit de plus, en clair.
     *
     * @param type     la nature de l'évaluation : initiale, réévaluation…
     * @param numero   le numéro de l'évaluation dans le RSIPA
     * @param sommaire le sommaire de l'évaluation OEMC
     */
    public record Precisions(Optional<String> type, Optional<String> numero, Optional<String> sommaire) {

        public static final int TYPE_MAXIMAL = 60;
        public static final int NUMERO_MAXIMAL = 40;
        public static final int SOMMAIRE_MAXIMAL = 1000;

        public Precisions {
            type = admissible(type, TYPE_MAXIMAL);
            numero = admissible(numero, NUMERO_MAXIMAL);
            sommaire = admissible(sommaire, SOMMAIRE_MAXIMAL);
        }

        public static Precisions aucune() {
            return new Precisions(Optional.empty(), Optional.empty(), Optional.empty());
        }

        private static Optional<String> admissible(Optional<String> texte, int maximum) {
            Optional<String> propre = (texte == null ? Optional.<String>empty() : texte).map(String::strip)
                    .filter(valeur -> !valeur.isEmpty());
            if (propre.filter(valeur -> !TexteRsipa.estAdmissible(valeur, maximum)).isPresent()) {
                throw new RegleMetierViolee("refus.domaine.usager.precision-rsipa-inadmissible",
                        "Une précision du RSIPA tient en {{maximum}} caractères et ne commence pas par =, +, - ou @.",
                        ParametreDeRefus.nombre("maximum", maximum));
            }
            return propre;
        }
    }
}
