package ca.vinaitsolution.telesoin.domain.identite;

/**
 * Critère 18.8 (ADR-0082) — un rôle, ou le cumul des rôles d'une personne, réunirait deux permissions que
 * l'établissement a déclarées incompatibles. Le message nomme les deux permissions, qui les réunirait,
 * et le motif de la règle : l'administration doit savoir quoi retirer.
 */
public class PermissionsIncompatibles extends RoleInvalide {

    private final transient IncompatibiliteDePermissions regle;

    public PermissionsIncompatibles(IncompatibiliteDePermissions regle, String detenteur) {
        super(("Séparation des tâches : les permissions « %s » et « %s » ne peuvent appartenir à une même personne, "
                + "et %s les réunirait. Motif de la règle : %s").formatted(regle.premiere(), regle.seconde(), detenteur,
                regle.motif()));
        this.regle = regle;
    }

    public IncompatibiliteDePermissions regle() {
        return regle;
    }
}
