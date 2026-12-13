package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Une version de la grille de prix d'un établissement (US-630, ADR-0250) : le modèle de licence retenu, le coût
 * unitaire annuel de chacun de ses items pour chaque année du contrat, les volumes du bordereau et le seuil d'alerte
 * de leur consommation.
 *
 * <p><strong>Versionnée, jamais réécrite</strong> : chaque saisie ajoute une version. Un relevé clos garde les prix
 * qu'il a appliqués; une grille corrigée ne change donc aucun mois déjà clos.
 *
 * <p>Les prix sont ceux du bordereau déposé : aucune valeur n'est semée par le code.
 */
public record GrilleDePrix(IdentifiantEtablissement etablissement, int version, ModeleDeLicence modele,
                           List<PrixDeLItem> prix, int seuilDAlerte, Instant saisieLe, String saisiePar) {

    public GrilleDePrix {
        if (etablissement == null || modele == null || saisieLe == null || saisiePar == null || saisiePar.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.grille-porte-etablissement-modele-auteur",
                    "Une grille de prix porte son établissement, son modèle de licence, sa date et son auteur.");
        }
        if (version < 1) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.version-de-grille-positive",
                    "Une version de grille de prix est numérotée à partir de 1.");
        }
        if (seuilDAlerte < 50 || seuilDAlerte > 100) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.seuil-d-alerte-borne",
                    "Le seuil d'alerte de la consommation du volume est compris entre 50 et 100 %.");
        }
        prix = List.copyOf(prix == null ? List.of() : prix);
        exigerLesItemsDuModele(modele, prix);
    }

    private static void exigerLesItemsDuModele(ModeleDeLicence modele, List<PrixDeLItem> prix) {
        Set<String> vus = new HashSet<>();
        for (PrixDeLItem unPrix : prix) {
            if (unPrix.item().modele() != modele) {
                throw new RegleMetierViolee("refus.domaine.facturationusagers.item-hors-du-modele",
                        "Un item de la grille appartient au modèle de licence retenu : items 5 à 10 pour les "
                                + "utilisateurs, 11 et 12 pour les usagers.");
            }
            if (!vus.add(unPrix.item() + "/" + unPrix.annee())) {
                throw new RegleMetierViolee("refus.domaine.facturationusagers.prix-en-double",
                        "Un item n'a qu'un prix par année du contrat.");
            }
        }
    }

    /** Le prix de cet item pour cette année du contrat, s'il est saisi. */
    public Optional<PrixDeLItem> prixDe(ItemDuBordereau item, int annee) {
        return prix.stream().filter(unPrix -> unPrix.item() == item && unPrix.annee() == annee).findFirst();
    }

    /** La version suivante, saisie maintenant : la grille en vigueur ne change pas, une autre la remplace. */
    public GrilleDePrix suivante(ModeleDeLicence nouveauModele, List<PrixDeLItem> nouveauxPrix, int nouveauSeuil,
                                 Instant le, String par) {
        return new GrilleDePrix(etablissement, version + 1, nouveauModele, nouveauxPrix, nouveauSeuil, le, par);
    }
}
