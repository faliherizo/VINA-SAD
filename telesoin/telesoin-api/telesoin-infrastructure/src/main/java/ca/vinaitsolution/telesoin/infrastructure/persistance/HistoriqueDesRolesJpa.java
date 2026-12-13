package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.MouvementDAttribution;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.VersionDeRole;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Versions publiées des rôles et registre des attributions (Liquibase 057; ADR-0229), en ajout seul : ni mise
 * à jour ni suppression — la base le refuse d'ailleurs elle-même.
 *
 * <p>Appelé par {@link DepotRolesDEtablissementJpa} dans sa propre transaction, sous le verrou des
 * rôles de l'établissement : deux publications concurrentes ne peuvent prendre le même numéro.
 */
@Component
class HistoriqueDesRolesJpa {

    private final VersionsDeRolesRepository versions;
    private final MouvementsDAttributionDeRolesRepository mouvements;
    private final Supplier<UUID> identifiants;
    private final JsonFige json = new JsonFige();

    @Autowired
    HistoriqueDesRolesJpa(VersionsDeRolesRepository versions, MouvementsDAttributionDeRolesRepository mouvements) {
        this(versions, mouvements, UUID::randomUUID);
    }

    HistoriqueDesRolesJpa(VersionsDeRolesRepository versions, MouvementsDAttributionDeRolesRepository mouvements,
                          Supplier<UUID> identifiants) {
        this.versions = versions;
        this.mouvements = mouvements;
        this.identifiants = identifiants;
    }

    /** Publie une version de chaque rôle que sa dernière version ne décrit plus. */
    void publier(IdentifiantEtablissement etablissement, List<RoleDEtablissement> roles,
                 SignatureDeVersion signature) {
        Map<IdentifiantRole, VersionDeRole> dernieres = versions
                .findByEtablissementOrderByRoleAscVersionAsc(etablissement.code()).stream()
                .map(ligne -> ligne.versDomaine(json))
                .collect(Collectors.toMap(VersionDeRole::role, Function.identity(), (ancienne, recente) -> recente));
        for (RoleDEtablissement role : roles) {
            VersionDeRole derniere = dernieres.get(role.id());
            if (derniere == null || !derniere.decrit(role)) {
                versions.save(VersionDeRoleJpa.de(etablissement, VersionDeRole.publier(role, derniere, signature),
                        json));
            }
        }
    }

    List<VersionDeRole> versions(IdentifiantEtablissement etablissement, IdentifiantRole role) {
        return versions.findByEtablissementAndRoleOrderByVersionAsc(etablissement.code(), role.valeur()).stream()
                .map(ligne -> ligne.versDomaine(json)).toList();
    }

    void inscrire(IdentifiantEtablissement etablissement, MouvementDAttribution mouvement) {
        mouvements.save(MouvementDAttributionDeRoleJpa.de(identifiants.get(), etablissement, mouvement));
    }

    List<MouvementDAttribution> mouvements(IdentifiantEtablissement etablissement, IdentifiantRole role) {
        return mouvements.findByEtablissementAndRoleOrderBySigneAAscIdentifiantAsc(etablissement.code(),
                role.valeur()).stream().map(MouvementDAttributionDeRoleJpa::versDomaine).toList();
    }
}
