package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.signature.Intervenant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Ce qu'est la personne qui signe au moment où elle signe (ADR-0041) : ses rôles d'établissement actifs —
 * rôles de départ repris de ses rôles codés et rôles personnalisés attribués, comme pour ses permissions
 * (ADR-0007) —, les équipes dont elle est membre (circuit par groupes, ADR-0173), son nom et la profession
 * qu'elle déclare.
 *
 * <p>Les rôles se relisent à chaque acte : un rôle retiré hier ne permet plus de cosigner aujourd'hui. La
 * profession, déclarée par la personne elle-même, n'est que consignée : elle ne décide de rien.
 */
public class QualitesDesIntervenants {

    private final ChargementDesRoles roles;
    private final DepotAttributionsDeRoles attributions;
    private final DepotProfils profils;
    private final ConsulterLesReferentiels referentiels;
    private final EquipesDesSignataires equipes;

    public QualitesDesIntervenants(ChargementDesRoles roles, DepotAttributionsDeRoles attributions,
                                   DepotProfils profils, ConsulterLesReferentiels referentiels,
                                   EquipesDesSignataires equipes) {
        this.roles = roles;
        this.attributions = attributions;
        this.profils = profils;
        this.referentiels = referentiels;
        this.equipes = equipes;
    }

    /** Les équipes que la matrice peut nommer, et celles qu'elle nomme déjà, pour leurs libellés (ADR-0173). */
    public EquipesDesSignataires equipes() {
        return equipes;
    }

    /** La personne du contexte, telle qu'elle signerait maintenant. */
    public Intervenant de(ContexteAutorisation contexte) {
        Set<IdentifiantRole> attribues = attributions.rolesDe(contexte.etablissement(),
                contexte.identifiantUtilisateur());
        List<Intervenant.Role> tenus = roles.charger(contexte.etablissement()).roles().stream()
                .filter(RoleDEtablissement::actif)
                .filter(role -> role.depart().map(contexte.roles()::contains).orElse(false)
                        || attribues.contains(role.id()))
                .map(QualitesDesIntervenants::role)
                .toList();
        ProfilUtilisateur profil = profils.parIdentifiant(contexte.identifiantUtilisateur(), contexte.etablissement())
                .orElseGet(() -> ProfilUtilisateur.parDefaut(contexte.identifiantUtilisateur(),
                        contexte.etablissement()));
        Referentiel professions = referentiels.referentiel(contexte.etablissement(),
                ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION);
        return new Intervenant(contexte.identifiantUtilisateur(), profil.nomAffichage(), tenus,
                profil.libelleProfession(professions), equipes.de(contexte));
    }

    /** Les rôles actifs de l'établissement, que la règle peut exiger, dans l'ordre de leurs libellés. */
    public List<Intervenant.Role> rolesActifs(IdentifiantEtablissement etablissement) {
        return roles.charger(etablissement).roles().stream()
                .filter(RoleDEtablissement::actif)
                .map(QualitesDesIntervenants::role)
                .sorted(Comparator.comparing(Intervenant.Role::libelle))
                .toList();
    }

    /** Tous les rôles de l'établissement, actifs ou non : un rôle désactivé garde son libellé à la relecture. */
    public List<RoleDEtablissement> roles(IdentifiantEtablissement etablissement) {
        return roles.charger(etablissement).roles();
    }

    /** Le libellé de ce code de rôle parmi ces rôles; le code lui-même s'il n'y figure plus. */
    static String libelle(List<RoleDEtablissement> roles, String code) {
        Optional<RoleDEtablissement> trouve = roles.stream().filter(role -> role.code().equals(code)).findFirst();
        return trouve.map(RoleDEtablissement::libelle).orElse(code);
    }

    private static Intervenant.Role role(RoleDEtablissement role) {
        return new Intervenant.Role(role.code(), role.libelle());
    }
}
