package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Une évaluation du RSIPA versée au dossier de l'usager (addenda 1, Q13; critères 4.4 et 3.2; ADR-0177), avec sa
 * provenance : le RSIPA, le fichier, la ligne, la version du format qui l'a lue, qui l'a importée et quand. Elle ne se
 * réécrit pas : une évaluation nouvelle s'ajoute, et la plus récente fait foi.
 */
public record EvaluationRsipa(UUID identifiant, IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                              ContenuDEvaluationRsipa contenu, Provenance provenance) {

    /** Le système d'où vient toute évaluation ainsi versée. */
    public static final String SOURCE = "RSIPA";

    /**
     * D'où vient l'évaluation.
     *
     * @param empreinte l'empreinte de l'évaluation, qui rend un second versement sans effet
     */
    public record Provenance(Origine origine, String empreinte, String importePar, Instant importeLe) {

        public Provenance {
            if (origine == null || empreinte == null || empreinte.isBlank() || importePar == null
                    || importePar.isBlank() || importeLe == null) {
                throw new RegleMetierViolee("refus.domaine.usager.provenance-rsipa-complete",
                        "Une évaluation versée dit d'où elle vient, qui l'a importée et quand.");
            }
        }

        /** La même provenance pour une autre évaluation du même fichier. */
        public Provenance avecEmpreinte(String autre) {
            return new Provenance(origine, autre, importePar, importeLe);
        }
    }

    /**
     * Le fichier et la ligne d'où l'évaluation a été lue.
     *
     * @param versionDuFormat la version du format de l'établissement qui l'a lue (0 : le gabarit d'hypothèse)
     */
    public record Origine(String nomDuFichier, String empreinteDuFichier, int ligne, int versionDuFormat) {

        public Origine {
            if (nomDuFichier == null || nomDuFichier.isBlank() || empreinteDuFichier == null
                    || empreinteDuFichier.isBlank() || ligne < 2 || versionDuFormat < 0) {
                throw new RegleMetierViolee("refus.domaine.usager.origine-rsipa-complete",
                        "Une évaluation versée nomme son fichier, sa ligne et la version du format qui l'a lue.");
            }
        }
    }

    public EvaluationRsipa {
        if (identifiant == null || usager == null || etablissement == null || contenu == null || provenance == null) {
            throw new RegleMetierViolee("refus.domaine.usager.evaluation-rsipa-complete",
                    "Une évaluation du RSIPA versée nomme son usager, son établissement, son contenu et sa provenance.");
        }
    }
}
