package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.DepotRolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.MouvementDAttribution;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.VersionDeRole;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Doublure fidèle aux ports des rôles et des attributions : insertion ou mise à jour, aucune
 * suppression de rôle, une version publiée par rôle changé et un mouvement par geste effectif —
 * les règles de l'adaptateur JPA (FONC-T05).
 */
public class RolesEnMemoire implements DepotRolesDEtablissement, DepotAttributionsDeRoles {

    private final Map<String, Map<UUID, RoleDEtablissement>> roles = new HashMap<>();
    private final Map<UUID, List<VersionDeRole>> versions = new HashMap<>();
    private final Map<String, Set<IdentifiantRole>> attributions = new HashMap<>();
    private final List<MouvementDAttribution> mouvements = new ArrayList<>();
    private int ecritures;

    /** Nombre d'appels à {@link #enregistrer}, pour vérifier qu'une lecture n'écrit pas. */
    public int ecritures() {
        return ecritures;
    }

    @Override
    public List<RoleDEtablissement> roles(IdentifiantEtablissement etablissement) {
        return List.copyOf(roles.getOrDefault(etablissement.code(), Map.of()).values());
    }

    @Override
    public void enregistrer(RolesDEtablissement aEnregistrer, SignatureDeVersion signature) {
        ecritures++;
        Map<UUID, RoleDEtablissement> parId = roles.computeIfAbsent(aEnregistrer.etablissement().code(),
                cle -> new LinkedHashMap<>());
        for (RoleDEtablissement role : aEnregistrer.roles()) {
            parId.put(role.id().valeur(), role);
            List<VersionDeRole> publiees = versions.computeIfAbsent(role.id().valeur(), cle -> new ArrayList<>());
            VersionDeRole derniere = publiees.isEmpty() ? null : publiees.getLast();
            if (derniere == null || !derniere.decrit(role)) {
                publiees.add(VersionDeRole.publier(role, derniere, signature));
            }
        }
    }

    @Override
    public List<VersionDeRole> versions(IdentifiantEtablissement etablissement, IdentifiantRole role) {
        boolean duLEtablissement = roles.getOrDefault(etablissement.code(), Map.of()).containsKey(role.valeur());
        return duLEtablissement ? List.copyOf(versions.getOrDefault(role.valeur(), List.of())) : List.of();
    }

    @Override
    public Set<IdentifiantRole> rolesDe(IdentifiantEtablissement etablissement, String compte) {
        return Set.copyOf(attributions.getOrDefault(etablissement.code() + "/" + compte, Set.of()));
    }

    @Override
    public Set<String> comptesAyant(IdentifiantEtablissement etablissement, IdentifiantRole role) {
        return attributions.entrySet().stream()
                .filter(entree -> entree.getKey().startsWith(etablissement.code() + "/") && entree.getValue().contains(role))
                .map(entree -> entree.getKey().substring(etablissement.code().length() + 1))
                .collect(Collectors.toSet());
    }

    @Override
    public void attribuer(IdentifiantEtablissement etablissement, String compte, IdentifiantRole role,
                          SignatureDeVersion signature) {
        if (attributions.computeIfAbsent(etablissement.code() + "/" + compte, cle -> new HashSet<>()).add(role)) {
            mouvements.add(new MouvementDAttribution(role, compte, true, signature));
        }
    }

    @Override
    public void retirer(IdentifiantEtablissement etablissement, String compte, IdentifiantRole role,
                        SignatureDeVersion signature) {
        if (attributions.getOrDefault(etablissement.code() + "/" + compte, new HashSet<>()).remove(role)) {
            mouvements.add(new MouvementDAttribution(role, compte, false, signature));
        }
    }

    @Override
    public List<MouvementDAttribution> mouvements(IdentifiantEtablissement etablissement, IdentifiantRole role) {
        return mouvements.stream().filter(mouvement -> mouvement.role().equals(role)).toList();
    }
}
