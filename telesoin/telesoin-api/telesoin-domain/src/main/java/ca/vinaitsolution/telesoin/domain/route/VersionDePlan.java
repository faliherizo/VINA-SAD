package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Une version du plan de routes d'une équipe pour un jour (critère 6.6, ADR-0062), en ajout seul : chaque
 * optimisation, relance ou réaffectation en ajoute une, et les précédentes restent lisibles — la route planifiée ne
 * se réécrit pas.
 */
public record VersionDePlan(UUID identifiant, IdentifiantEtablissement etablissement, IdentifiantEquipe equipe,
                            LocalDate jour, int numero, Origine origine, String par, Instant le, String motif,
                            PlanDeRoutes plan) {

    /** Ce qui a produit la version. */
    public enum Origine {
        OPTIMISATION("Optimisation"),
        RELANCE("Relance après verrouillage"),
        REAFFECTATION("Réaffectation"),
        /** Une route modifiée à la main par le répartiteur (critère 6.2, ADR-0073). */
        MODIFICATION("Modification à la main");

        private final String enClair;

        Origine(String enClair) {
            this.enClair = enClair;
        }

        public String enClair() {
            return enClair;
        }
    }

    public VersionDePlan {
        if (identifiant == null || etablissement == null || equipe == null || jour == null || origine == null
                || le == null || plan == null) {
            throw new RegleMetierViolee("refus.domaine.route.version-plan-nomme-equipe-jour-origine-instant",
                    "Une version de plan nomme son équipe, son jour, son origine et son instant.");
        }
        if (numero < 1) {
            throw new RegleMetierViolee("refus.domaine.route.versions-plan-numerotent-partir-1",
                    "Les versions d'un plan se numérotent à partir de 1.");
        }
        if (par == null || par.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.route.version-plan-nomme-qui-produite",
                    "Une version de plan nomme qui l'a produite.");
        }
        motif = motif == null || motif.isBlank() ? null : motif.strip();
    }
}
