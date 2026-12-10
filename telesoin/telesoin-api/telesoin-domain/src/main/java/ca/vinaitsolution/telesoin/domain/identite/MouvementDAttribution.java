package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;

/**
 * Une attribution d'un rôle personnalisé à un compte, ou son retrait (FONC-T05).
 *
 * <p>Le journal d'utilisation dit qu'un rôle a été administré, non lequel ni à qui : c'est ce
 * registre, en ajout seul, qui répond à « qui détenait ce rôle tel jour? ». Il ne garde que les
 * mouvements effectifs : attribuer un rôle déjà détenu, ou retirer un rôle absent, n'y inscrit rien.
 *
 * @param attribution vrai pour une attribution, faux pour un retrait
 */
public record MouvementDAttribution(IdentifiantRole role, String compte, boolean attribution,
                                    SignatureDeVersion signature) {

    public MouvementDAttribution {
        if (role == null || compte == null || compte.isBlank() || signature == null) {
            throw new RoleInvalide("refus.domaine.identite.mouvement-attribution-porte-role-compte-signature",
                    "Un mouvement d'attribution porte son rôle, son compte et sa signature.");
        }
    }
}
