package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.Set;

/**
 * Le droit de lire les données qu'un détail d'indicateur montre (critère 11.2 du Devis, ADR-0034 et ADR-0220) : la
 * permission de la liste d'origine, les rôles de départ qui la portent, et si sa portée d'équipe borne la lecture.
 *
 * <p>Le détail ne s'ouvre jamais plus large que la liste d'origine : qui ne lit pas les alertes ne lit pas le détail
 * du rapport des alertes, et qui ne lit les demandes que de ses équipes n'en voit pas d'autres derrière une ligne.
 *
 * @param porteeDEquipe vrai si les éléments sont rattachés à une équipe et que la portée d'équipe de la permission
 *                      s'applique; faux pour des données de tout l'établissement (appareils, journal)
 */
public record DroitDesDonnees(String permission, Set<Role> rolesDeDepart, boolean porteeDEquipe) {

    public DroitDesDonnees {
        if (permission == null || permission.isBlank() || rolesDeDepart == null || rolesDeDepart.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.rapport.droit-des-donnees-nomme-sa-permission",
                    "Le droit des données d'un détail nomme sa permission et ses rôles de départ.");
        }
        rolesDeDepart = Set.copyOf(rolesDeDepart);
    }

    /** Les rôles de départ, dans la forme qu'attend la vérification d'une permission. */
    public Role[] roles() {
        return rolesDeDepart.stream().sorted().toArray(Role[]::new);
    }
}
