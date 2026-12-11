package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.DepotRolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.MouvementDAttribution;
import ca.vinaitsolution.telesoin.domain.identite.PorteeDuRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.VersionDeRole;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des rôles d'établissement et de leurs attributions (DYN-04), avec leur historique
 * en ajout seul (FONC-T05) écrit dans la même transaction.
 */
@Repository
public class DepotRolesDEtablissementJpa implements DepotRolesDEtablissement, DepotAttributionsDeRoles {

    private final Repositories.RoleEtablissementRepository roles;
    private final Repositories.AttributionRoleRepository attributions;
    private final HistoriqueDesRolesJdbc historique;

    public DepotRolesDEtablissementJpa(Repositories.RoleEtablissementRepository roles,
                                       Repositories.AttributionRoleRepository attributions, JdbcClient jdbc,
                                       DialecteSql dialecte) {
        this.roles = roles;
        this.attributions = attributions;
        this.historique = new HistoriqueDesRolesJdbc(jdbc, new JsonFige(), UUID::randomUUID, dialecte);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoleDEtablissement> roles(IdentifiantEtablissement etablissement) {
        return roles.findByEtablissement(etablissement.code()).stream()
                .map(ligne -> new RoleDEtablissement(new IdentifiantRole(ligne.id()), etablissement, ligne.code(),
                        ligne.libelle(), new TreeSet<>(ligne.permissions()), ligne.actif(),
                        ligne.roleDeDepart() == null ? null : Role.valueOf(ligne.roleDeDepart()),
                        ligne.consommeLicence(), PorteeDuRole.valueOf(ligne.portee())))
                .toList();
    }

    /**
     * Insère ou met à jour chaque rôle; n'en retire aucun. Les lignes existantes sont relues sous
     * verrou : une écriture concurrente attend la précédente et repart de l'état qu'elle a laissé.
     * Les rôles écrits, puis les versions de ceux qui ont changé, sous ce même verrou.
     */
    @Override
    @Transactional
    public void enregistrer(RolesDEtablissement aEnregistrer, SignatureDeVersion signature) {
        String etablissement = aEnregistrer.etablissement().code();
        Map<UUID, RoleEtablissementJpa> existants = roles.verrouillerParEtablissement(etablissement).stream()
                .collect(Collectors.toMap(RoleEtablissementJpa::id, Function.identity()));
        for (RoleDEtablissement role : aEnregistrer.roles()) {
            RoleEtablissementJpa ligne = existants.computeIfAbsent(role.id().valeur(), id -> new RoleEtablissementJpa(
                    id, etablissement, role.code(), role.depart().map(Role::name).orElse(null), role.consommeLicence()));
            ligne.actualiser(role.libelle(), role.actif(), role.permissions());
            ligne.porter(role.portee().name());
            roles.save(ligne);
        }
        roles.flush();
        historique.publier(aEnregistrer.etablissement(), aEnregistrer.roles(), signature);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VersionDeRole> versions(IdentifiantEtablissement etablissement, IdentifiantRole role) {
        return historique.versions(etablissement, role);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<IdentifiantRole> rolesDe(IdentifiantEtablissement etablissement, String compte) {
        return attributions.findByEtablissementAndCompte(etablissement.code(), compte).stream()
                .map(ligne -> new IdentifiantRole(ligne.roleId()))
                .collect(Collectors.toSet());
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> comptesAyant(IdentifiantEtablissement etablissement, IdentifiantRole role) {
        return attributions.findByEtablissementAndRoleId(etablissement.code(), role.valeur()).stream()
                .map(AttributionRoleJpa::compte)
                .collect(Collectors.toSet());
    }

    /** N'inscrit un mouvement que si le compte n'avait pas déjà le rôle. */
    @Override
    @Transactional
    public void attribuer(IdentifiantEtablissement etablissement, String compte, IdentifiantRole role,
                          SignatureDeVersion signature) {
        if (attributions.existsById(new AttributionRoleJpa.Cle(etablissement.code(), compte, role.valeur()))) {
            return;
        }
        attributions.saveAndFlush(new AttributionRoleJpa(etablissement.code(), compte, role.valeur()));
        historique.inscrire(etablissement, new MouvementDAttribution(role, compte, true, signature));
    }

    /** N'inscrit un mouvement que si le compte avait le rôle. */
    @Override
    @Transactional
    public void retirer(IdentifiantEtablissement etablissement, String compte, IdentifiantRole role,
                        SignatureDeVersion signature) {
        AttributionRoleJpa.Cle cle = new AttributionRoleJpa.Cle(etablissement.code(), compte, role.valeur());
        if (!attributions.existsById(cle)) {
            return;
        }
        attributions.deleteById(cle);
        historique.inscrire(etablissement, new MouvementDAttribution(role, compte, false, signature));
    }

    @Override
    @Transactional(readOnly = true)
    public List<MouvementDAttribution> mouvements(IdentifiantEtablissement etablissement, IdentifiantRole role) {
        return historique.mouvements(etablissement, role);
    }
}
