package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;

/**
 * Port de la signature de l'usager <strong>sur place</strong>, dans une session intégrée du fournisseur de signature
 * (critère 7.6, ADR-0209) : l'usager, ou son représentant légal, signe sur l'appareil de l'intervenant présent, sans
 * compte ni courriel. Seuls l'empreinte du récapitulatif, le nom déclaré du signataire et, pour un représentant, celui
 * de la personne représentée partent chez le fournisseur.
 *
 * <p>Contrat commun aux implémentations :
 * <ul>
 *   <li>{@link #offre} est vide dans un établissement qui ne l'a pas retenue; {@link #ouvrir} y est alors refusé;</li>
 *   <li>{@link #sceauDeLaSignature} ne rend un sceau que si le fournisseur dit l'enveloppe signée, et sur exactement
 *       l'empreinte demandée; autrement, un refus qui dit où elle en est;</li>
 *   <li>{@link #annuler} abandonne une enveloppe non signée, et seulement si elle porte l'empreinte donnée.</li>
 * </ul>
 */
public interface SignaturesSurPlace {

    /** Le fournisseur retenu par l'établissement et l'origine de son interface intégrée, s'il en a retenu un. */
    Optional<OffreDeSignatureSurPlace> offre(IdentifiantEtablissement etablissement);

    SessionDeSignatureSurPlace ouvrir(DemandeDeSignatureSurPlace demande);

    /** Le sceau du fournisseur sur l'empreinte signée dans cette enveloppe, relu chez lui. */
    SceauDeLaPreuve sceauDeLaSignature(IdentifiantEtablissement etablissement, String enveloppe, String empreinte);

    /** Abandonne l'enveloppe que le signataire n'a pas signée (fenêtre fermée, refus). */
    void annuler(IdentifiantEtablissement etablissement, String enveloppe, String empreinte);
}
