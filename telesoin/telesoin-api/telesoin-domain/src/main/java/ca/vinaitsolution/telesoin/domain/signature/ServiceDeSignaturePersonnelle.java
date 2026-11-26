package ca.vinaitsolution.telesoin.domain.signature;

/**
 * Le port du fournisseur de signature personnelle (critère 4.8, ADR-0126) : le signataire signe lui-même, dans une
 * session du fournisseur intégrée à Télésoin, une enveloppe en mode « empreinte ».
 *
 * <p>Contrat commun à toutes les implémentations, éprouvé par une même suite contre chacune :
 * <ul>
 *   <li>{@link #ouvrir} rend une session neuve, propre à la demande, et n'envoie que l'empreinte;</li>
 *   <li>{@link #issue} d'une enveloppe que le signataire n'a pas encore traitée est {@code EN_COURS}; signée, elle
 *       porte un sceau de ce fournisseur sur exactement l'empreinte demandée; refusée ou annulée, elle le dit;</li>
 *   <li>une enveloppe inconnue ou d'une autre application est refusée, jamais dite signée;</li>
 *   <li>un fournisseur injoignable ou qui refuse l'application lève {@link SignatureElectroniqueIndisponible}.</li>
 * </ul>
 */
public interface ServiceDeSignaturePersonnelle {

    /** Le code du fournisseur. */
    String fournisseur();

    SessionDeSignaturePersonnelle ouvrir(DemandeDeSignaturePersonnelle demande);

    /** L'état de l'enveloppe chez le fournisseur; signée, la signature recueillie et le sceau de l'empreinte. */
    IssueDeSignaturePersonnelle issue(EnveloppeDeSignature enveloppe, EmpreinteDuContenu empreinte);

    /** Annule une enveloppe que le signataire n'a pas signée (fenêtre fermée, abandon). */
    void annuler(EnveloppeDeSignature enveloppe);
}
