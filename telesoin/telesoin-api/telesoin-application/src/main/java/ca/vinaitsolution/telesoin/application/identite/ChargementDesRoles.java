package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.identite.DepotRolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.VersionDeRole;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Charge les rôles d'un établissement, semés des modèles à la première lecture (DYN-04).
 *
 * <p>Semer à la lecture : un établissement inscrit avant cette version reçoit ses rôles de départ
 * sans migration. Un rôle ne se supprimant jamais, un établissement sans rôle n'a jamais été semé.
 *
 * <p>Toute écriture est signée (FONC-T05) : par la personne qui agit, ou par la plateforme quand
 * c'est elle qui sème ou réaligne les rôles de départ.
 */
public class ChargementDesRoles {

    private final List<ModeleDeRole> modeles;
    private final DepotRolesDEtablissement depot;
    private final Supplier<UUID> identifiants;
    private final Clock horloge;

    public ChargementDesRoles(List<ModeleDeRole> modeles, DepotRolesDEtablissement depot,
                              Supplier<UUID> identifiants, Clock horloge) {
        this.modeles = List.copyOf(modeles);
        this.depot = depot;
        this.identifiants = identifiants;
        this.horloge = horloge;
    }

    public RolesDEtablissement charger(IdentifiantEtablissement etablissement) {
        List<RoleDEtablissement> roles = depot.roles(etablissement);
        if (!roles.isEmpty()) {
            return alignerSurLesModeles(etablissement, roles);
        }
        RolesDEtablissement semes = RolesDEtablissement.semer(etablissement, modeles, identifiants);
        try {
            depot.enregistrer(semes, SignatureDeVersion.plateforme(horloge.instant()));
        } catch (RuntimeException semeEntreTemps) {
            return dejaSemes(etablissement, semeEntreTemps);
        }
        return semes;
    }

    /**
     * Deux lectures simultanées d'un établissement jamais semé sèment chacune, et la seconde heurte
     * l'unicité du code de rôle. Le cas est ordinaire depuis que la voie temps réel résout les
     * permissions de plusieurs trames en parallèle : une connexion qui s'abonne et envoie à la fois
     * voyait l'une de ses trames échouer. Si les rôles existent désormais, l'autre fil a semé : on lit
     * les siens. Sinon, l'échec est réel et remonte tel quel.
     */
    private RolesDEtablissement dejaSemes(IdentifiantEtablissement etablissement, RuntimeException echec) {
        List<RoleDEtablissement> roles = depot.roles(etablissement);
        if (roles.isEmpty()) {
            throw echec;
        }
        return alignerSurLesModeles(etablissement, roles);
    }

    /**
     * Un rôle de départ ne se recompose pas à l'écran : son modèle codé fait foi. Une permission
     * ajoutée à un modèle (nouvelle fonction livrée) doit donc atteindre les établissements déjà
     * semés — sinon leur intervenante se voit refuser l'écran que la livraison vient de lui ouvrir.
     * On n'écrit que si un rôle a effectivement changé.
     */
    private RolesDEtablissement alignerSurLesModeles(IdentifiantEtablissement etablissement,
                                                     List<RoleDEtablissement> roles) {
        List<RoleDEtablissement> alignes = roles.stream().map(this::aligner).toList();
        RolesDEtablissement resultat = RolesDEtablissement.de(etablissement, alignes);
        if (!alignes.equals(roles)) {
            depot.enregistrer(resultat, SignatureDeVersion.plateforme(horloge.instant()));
        }
        return resultat;
    }

    private RoleDEtablissement aligner(RoleDEtablissement role) {
        return modeles.stream()
                .filter(modele -> role.roleDeDepart() != null && modele.roleDeDepart() == role.roleDeDepart())
                .findFirst()
                .filter(modele -> !modele.permissions().equals(role.permissions()))
                .map(modele -> new RoleDEtablissement(role.id(), role.etablissement(), role.code(), role.libelle(),
                        modele.permissions(), role.actif(), role.roleDeDepart(), role.consommeLicence()))
                .orElse(role);
    }

    public void enregistrer(RolesDEtablissement roles, SignatureDeVersion signature) {
        depot.enregistrer(roles, signature);
    }

    /** La signature de qui agit, à l'instant de l'horloge. */
    public SignatureDeVersion signature(ContexteAutorisation contexte) {
        return new SignatureDeVersion(contexte.identifiantUtilisateur(), horloge.instant());
    }

    public List<VersionDeRole> versions(IdentifiantEtablissement etablissement, IdentifiantRole role) {
        return depot.versions(etablissement, role);
    }

    public UUID nouvelIdentifiant() {
        return identifiants.get();
    }
}
