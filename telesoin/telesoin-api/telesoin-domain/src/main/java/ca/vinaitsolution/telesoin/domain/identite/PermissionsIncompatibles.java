package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;

/**
 * Critère 18.8 (ADR-0082) — un rôle, ou le cumul des rôles d'une personne, réunirait deux permissions que
 * l'établissement a déclarées incompatibles. Le message nomme les deux permissions, qui les réunirait,
 * et le motif de la règle : l'administration doit savoir quoi retirer.
 */
public class PermissionsIncompatibles extends RoleInvalide {

    private final transient IncompatibiliteDePermissions regle;

    public PermissionsIncompatibles(IncompatibiliteDePermissions regle, String detenteur) {
        super("refus.domaine.identite.permissions-incompatibles",
                "Séparation des tâches : les permissions « {{premiere}} » et « {{seconde}} » ne peuvent appartenir à "
                        + "une même personne, et {{detenteur}} les réunirait. Motif de la règle : {{motif}}",
                ParametreDeRefus.texte("premiere", String.valueOf(regle.premiere())),
                ParametreDeRefus.texte("seconde", String.valueOf(regle.seconde())),
                ParametreDeRefus.texte("detenteur", detenteur), ParametreDeRefus.texte("motif", regle.motif()));
        this.regle = regle;
    }

    public IncompatibiliteDePermissions regle() {
        return regle;
    }
}
