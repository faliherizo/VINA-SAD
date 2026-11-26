package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.signature.DepotEvenementsDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotSignaturesPersonnelles;
import ca.vinaitsolution.telesoin.domain.signature.EvenementDeSignatureRecu;
import ca.vinaitsolution.telesoin.domain.signature.SignaturePersonnelleEnCours;
import java.util.Optional;

/**
 * Les événements signés d'un fournisseur de signature (ADR-0126) : chacun est consigné une fois au journal des
 * événements reçus — une seconde livraison du même événement n'a aucun effet —, et l'état qu'il annonce s'applique à
 * la signature personnelle qu'il désigne. Il ne consigne aucun acte : la conclusion relit l'état chez le fournisseur
 * au nom de la personne qui signe. L'authenticité de l'événement est vérifiée par le transport, avant qu'il arrive ici.
 */
public final class RecevoirLesEvenementsDeSignature {

    private final DepotSignaturesPersonnelles signatures;
    private final DepotEvenementsDeSignature evenements;
    private final UniteDeSignature unite;

    public RecevoirLesEvenementsDeSignature(DepotSignaturesPersonnelles signatures, DepotEvenementsDeSignature evenements,
                                            UniteDeSignature unite) {
        this.signatures = signatures;
        this.evenements = evenements;
        this.unite = unite;
    }

    /** Vrai si l'événement était nouveau. */
    public boolean recevoir(EvenementDeSignatureRecu evenement) {
        boolean[] nouveau = {false};
        unite.executer(() -> {
            Optional<SignaturePersonnelleEnCours> designee = signatures.parEnveloppe(evenement.enveloppe())
                    .filter(signature -> signature.fournisseur().equals(evenement.fournisseur()));
            nouveau[0] = evenements.consigner(evenement, designee.map(SignaturePersonnelleEnCours::etablissement));
            if (nouveau[0]) {
                designee.flatMap(signature -> evenement.annonce().map(statut -> signature.selon(statut,
                        evenement.recuLe())).filter(selon -> selon != signature)).ifPresent(signatures::changer);
            }
        });
        return nouveau[0];
    }
}
