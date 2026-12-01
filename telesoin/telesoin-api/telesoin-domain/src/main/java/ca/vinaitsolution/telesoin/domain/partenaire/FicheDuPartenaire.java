package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Ce que le répertoire dit d'un partenaire à un moment donné (critère 8.1 du Devis, ADR-0047) : son nom,
 * son type (référentiel {@code type-de-partenaire}), ses coordonnées, les territoires qu'il dessert, les
 * services qu'il offre (référentiel {@code service-offert} du lot A1), sa capacité, ses responsables et son
 * statut. Chaque modification en fait une nouvelle version : rien ne se réécrit.
 *
 * @param territoires codes des territoires desservis (ADR-0024), au moins un
 * @param capacite    nombre de mandats que le partenaire peut tenir en même temps, s'il l'a déclaré
 * @param motif       pourquoi le partenaire est suspendu; exigé pour une suspension
 */
public record FicheDuPartenaire(String nom, IdentifiantValeur type, Coordonnees coordonnees,
                                Set<String> territoires, Set<IdentifiantValeur> services, Optional<Integer> capacite,
                                List<Responsable> responsables, StatutDuPartenaire statut, String motif) {

    static final int NOM_MAXIMAL = 200;
    static final int MOTIF_MAXIMAL = 500;
    static final int RESPONSABLES_MAXIMAUX = 10;

    public FicheDuPartenaire {
        nom = Coordonnees.nettoyer(nom, NOM_MAXIMAL, "Le nom du partenaire");
        motif = Coordonnees.nettoyer(motif, MOTIF_MAXIMAL, "Le motif du statut");
        if (nom == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.partenaire-nomme", "Un partenaire est nommé.");
        }
        if (type == null || coordonnees == null || statut == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.partenaire-type-coordonnees-statut",
                    "Un partenaire a un type, des coordonnées et un statut.");
        }
        territoires = territoires == null ? Set.of() : territoires.stream().filter(code -> code != null && !code.isBlank())
                .map(code -> code.strip().toUpperCase()).collect(Collectors.toUnmodifiableSet());
        services = services == null ? Set.of() : Set.copyOf(services);
        responsables = responsables == null ? List.of() : List.copyOf(responsables);
        capacite = capacite == null ? Optional.empty() : capacite;
        exigerLaDesserte(territoires, services);
        exigerDesResponsables(responsables);
        if (capacite.filter(valeur -> valeur < 1).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.capacite-declaree-compte-moins-mandat",
                    "Une capacité déclarée compte au moins un mandat.");
        }
        if (statut == StatutDuPartenaire.SUSPENDU && motif == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.suspension-dit-pourquoi-partenaire-suspendu",
                    "Une suspension dit pourquoi le partenaire est suspendu.");
        }
    }

    private static void exigerLaDesserte(Set<String> territoires, Set<IdentifiantValeur> services) {
        if (territoires.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.nommez-moins-territoire-desservi-partenaire",
                    "Nommez au moins un territoire desservi par le partenaire.");
        }
        if (services.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.nommez-moins-service-offert-partenaire",
                    "Nommez au moins un service offert par le partenaire.");
        }
    }

    private static void exigerDesResponsables(List<Responsable> responsables) {
        if (responsables.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.nommez-moins-responsable-chez-partenaire",
                    "Nommez au moins un responsable chez le partenaire.");
        }
        if (responsables.size() > RESPONSABLES_MAXIMAUX) {
            throw new RegleMetierViolee("refus.domaine.partenaire.repertoire-retient-plus-responsables-partenaire",
                    "Le répertoire retient au plus {{responsablesMaximaux}} responsables par partenaire.",
                    ParametreDeRefus.texte("responsablesMaximaux", String.valueOf(RESPONSABLES_MAXIMAUX)));
        }
    }

    public boolean estActif() {
        return statut == StatutDuPartenaire.ACTIF;
    }

    public boolean offre(IdentifiantValeur service) {
        return services.contains(service);
    }
}
