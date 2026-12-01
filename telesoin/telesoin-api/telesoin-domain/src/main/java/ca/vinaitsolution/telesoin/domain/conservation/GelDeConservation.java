package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Optional;
import java.util.UUID;

/**
 * Gel (« legal hold ») d'un usager ou d'une catégorie (Devis 16.19, ADR-0036) : tant qu'il est actif,
 * aucune épuration n'atteint ce qu'il vise.
 *
 * <p>Il vise soit un usager, soit une catégorie, jamais les deux ni rien. Il se pose et se lève une
 * fois chacun, chaque geste avec son motif et son autorité; rien ne s'efface de son histoire.
 */
public record GelDeConservation(UUID identifiant, IdentifiantEtablissement etablissement, Optional<UUID> usager,
                                Optional<IdentifiantValeur> categorie, ActeDeGel pose, Optional<ActeDeGel> levee) {

    public GelDeConservation {
        if (identifiant == null || etablissement == null || usager == null || categorie == null || pose == null
                || levee == null) {
            throw new RegleMetierViolee("refus.domaine.conservation.gel-porte-identifiant-etablissement-cible-pose",
                    "Un gel porte son identifiant, son établissement, sa cible et sa pose.");
        }
        if (usager.isPresent() == categorie.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.conservation.gel-vise-soit-usager-soit-categorie-conservation",
                    "Un gel vise soit un usager, soit une catégorie de conservation.");
        }
    }

    public static GelDeConservation surLUsager(UUID identifiant, IdentifiantEtablissement etablissement, UUID usager,
                                               ActeDeGel pose) {
        return new GelDeConservation(identifiant, etablissement, Optional.of(usager), Optional.empty(), pose,
                Optional.empty());
    }

    public static GelDeConservation surLaCategorie(UUID identifiant, IdentifiantEtablissement etablissement,
                                                   IdentifiantValeur categorie, ActeDeGel pose) {
        return new GelDeConservation(identifiant, etablissement, Optional.empty(), Optional.of(categorie), pose,
                Optional.empty());
    }

    public boolean estActif() {
        return levee.isEmpty();
    }

    /** Lève le gel; un gel ne se lève qu'une fois, et pas avant d'avoir été posé. */
    public GelDeConservation lever(ActeDeGel acte) {
        if (!estActif()) {
            throw new RegleMetierViolee("refus.domaine.conservation.gel-deja-leve", "Ce gel est déjà levé.");
        }
        if (acte.a().isBefore(pose.a())) {
            throw new RegleMetierViolee("refus.domaine.conservation.gel-leve-avant-avoir-ete-pose",
                    "Un gel ne se lève pas avant d'avoir été posé.");
        }
        return new GelDeConservation(identifiant, etablissement, usager, categorie, pose, Optional.of(acte));
    }

    /** Vrai si ce gel, actif, suspend l'épuration de cet usager. */
    public boolean suspendLUsager(UUID vise) {
        return estActif() && usager.filter(vise::equals).isPresent();
    }

    /** Vrai si ce gel, actif, suspend l'épuration de cette catégorie. */
    public boolean suspendLaCategorie(IdentifiantValeur visee) {
        return estActif() && categorie.filter(visee::equals).isPresent();
    }
}
