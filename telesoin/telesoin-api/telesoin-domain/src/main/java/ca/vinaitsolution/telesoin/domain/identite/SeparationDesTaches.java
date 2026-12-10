package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Critère 18.8 du Devis (ADR-0082) — les incompatibilités de permissions en vigueur dans un établissement.
 *
 * <p>Aucune n'est semée : la base livrée reste valide, et l'organisme déclare les siennes. Elles se
 * vérifient quand on compose un rôle et quand on attribue un rôle à une personne, sur le cumul de tous
 * ses rôles — désactivés compris, puisqu'une réactivation ne repasse par aucune vérification.
 */
public final class SeparationDesTaches {

    private final List<IncompatibiliteDePermissions> regles;

    private SeparationDesTaches(Collection<IncompatibiliteDePermissions> regles) {
        this.regles = regles.stream()
                .sorted(Comparator.comparing(IncompatibiliteDePermissions::premiere)
                        .thenComparing(IncompatibiliteDePermissions::seconde))
                .toList();
    }

    public static SeparationDesTaches de(Collection<IncompatibiliteDePermissions> regles) {
        return new SeparationDesTaches(regles == null ? List.of() : regles);
    }

    public List<IncompatibiliteDePermissions> regles() {
        return regles;
    }

    public IncompatibiliteDePermissions regle(UUID identifiant) {
        return regles.stream().filter(regle -> regle.identifiant().equals(identifiant)).findFirst()
                .orElseThrow(() -> new RessourceIntrouvable("refus.domaine.identite.aucune-incompatibilite-vigueur-etablissement",
                        "Aucune incompatibilité « {{identifiant}} » en vigueur dans cet établissement.",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
    }

    /**
     * Ajoute une règle. Refusée si la paire est déjà séparée, ou si un rôle de l'établissement la réunit
     * déjà : la règle serait violée dès sa déclaration, sans que personne ne l'ait vu.
     */
    public SeparationDesTaches declarer(IncompatibiliteDePermissions nouvelle, RolesDEtablissement roles) {
        if (regles.stream().anyMatch(nouvelle::memePaireQue)) {
            throw new RoleInvalide("refus.domaine.identite.permissions-declarees-incompatibles",
                    "Les permissions « {{premiere}} » et « {{seconde}} » sont déjà déclarées incompatibles.",
                    ParametreDeRefus.texte("premiere", String.valueOf(nouvelle.premiere())),
                    ParametreDeRefus.texte("seconde", String.valueOf(nouvelle.seconde())));
        }
        for (RoleDEtablissement role : roles.roles()) {
            if (nouvelle.estReuniePar(role.permissions())) {
                throw new RoleInvalide("refus.domaine.identite.role-reunit-retirez-deux-role-avant-declarer",
                        "Le rôle « {{libelle}} » réunit déjà « {{premiere}} » et « {{seconde}} » : retirez l'une "
                        + "des deux de ce rôle avant de les déclarer incompatibles.",
                        ParametreDeRefus.texte("libelle", String.valueOf(role.libelle())),
                        ParametreDeRefus.texte("premiere", String.valueOf(nouvelle.premiere())),
                        ParametreDeRefus.texte("seconde", String.valueOf(nouvelle.seconde())));
            }
        }
        List<IncompatibiliteDePermissions> toutes = new ArrayList<>(regles);
        toutes.add(nouvelle);
        return new SeparationDesTaches(toutes);
    }

    /** Un rôle ne réunit aucune paire séparée. */
    public void exigerRoleCompatible(RoleDEtablissement role) {
        exigerCompatible(role.permissions(), "le rôle « %s »".formatted(role.libelle()));
    }

    /** Le cumul des rôles d'une personne ne réunit aucune paire séparée. */
    public void exigerCumulCompatible(String compte, Set<String> permissionsDetenues) {
        exigerCompatible(permissionsDetenues, "le compte « %s »".formatted(compte));
    }

    /** Les permissions qu'une règle sépare de celle-ci, dans l'ordre alphabétique. */
    public SortedSet<String> incompatiblesAvec(String permission) {
        SortedSet<String> autres = new TreeSet<>();
        for (IncompatibiliteDePermissions regle : regles) {
            if (regle.concerne(permission)) {
                autres.add(regle.autreQue(permission));
            }
        }
        return autres;
    }

    private void exigerCompatible(Set<String> permissions, String detenteur) {
        for (IncompatibiliteDePermissions regle : regles) {
            if (regle.estReuniePar(permissions)) {
                throw new PermissionsIncompatibles(regle, detenteur);
            }
        }
    }
}
