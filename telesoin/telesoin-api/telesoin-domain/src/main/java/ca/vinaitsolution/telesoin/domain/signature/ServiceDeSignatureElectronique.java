package ca.vinaitsolution.telesoin.domain.signature;

/**
 * Le port du fournisseur de signature électronique (critère 4.8, ADR-0093).
 *
 * <p>Mode « empreinte » seulement : le fournisseur reçoit l'empreinte SHA-256 du contenu canonique, jamais le document
 * ni un renseignement de santé. Contrat commun à toutes les implémentations, éprouvé par une même suite de tests
 * contre chacune :
 * <ul>
 *   <li>{@link #sceller} rend un sceau de ce fournisseur, sur exactement cette empreinte;</li>
 *   <li>{@link #verifier} d'un sceau sur l'empreinte qu'il scelle le dit valide; sur toute autre empreinte, invalide;</li>
 *   <li>un sceau d'un autre fournisseur est refusé ({@link SceauDUnAutreFournisseur}) : seul celui qui l'a apposé le
 *       vérifie;</li>
 *   <li>un fournisseur injoignable ou qui refuse l'application lève {@link SignatureElectroniqueIndisponible}, jamais
 *       un sceau ou un verdict inventé.</li>
 * </ul>
 */
public interface ServiceDeSignatureElectronique {

    /** Le code du fournisseur, inscrit dans chaque sceau qu'il appose. */
    String fournisseur();

    /** Vrai si ce fournisseur joint à ses sceaux le jeton d'une autorité d'horodatage tierce (US-653, ADR-0273). */
    boolean horodate();

    SceauElectronique sceller(EmpreinteDuContenu empreinte);

    VerificationDuSceau verifier(EmpreinteDuContenu empreinte, SceauElectronique sceau);
}
