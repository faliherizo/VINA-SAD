package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;

/**
 * Une version de la règle d'une catégorie au calendrier de conservation (Devis 16.19, ADR-0036).
 *
 * <p>Une version ne change jamais : la suivante la remplace à sa date d'entrée en vigueur, et
 * l'historique dit à toute date quelle règle s'appliquait.
 */
public record RegleDeConservation(Consignation consignation, IdentifiantValeur categorie, int version,
                                  TermesDeLaRegle termes) {

    public RegleDeConservation {
        if (consignation == null || categorie == null || termes == null) {
            throw new RegleMetierViolee("refus.domaine.conservation.regle-conservation-porte-consignation-categorie-termes",
                    "Une règle de conservation porte sa consignation, sa catégorie et ses termes.");
        }
        if (version < 1) {
            throw new RegleMetierViolee("refus.domaine.conservation.versions-regle-numerotent-partir-1",
                    "Les versions d'une règle se numérotent à partir de 1.");
        }
    }

    /** « 24 mois après Inscription de l'usager », pour le rapport et l'écran; « , puis archiver » s'il y a lieu. */
    public String enClair() {
        DureeDeConservation duree = termes.duree();
        String enClair = duree.estEnMois()
                ? "%s après « %s »".formatted(duree.enClair(), termes.pointDeDepart().libelle())
                : duree.enClair();
        return termes.aLEcheance() == ActionALEcheance.ARCHIVER ? enClair + ", puis archiver" : enClair;
    }

    /** Vrai si la version archive le dossier à l'échéance, au lieu de le détruire (ADR-0092). */
    public boolean archive() {
        return termes.aLEcheance() == ActionALEcheance.ARCHIVER;
    }
}
