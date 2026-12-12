package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.UsageDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.VoieDeSignature;

/**
 * La voie de signature qu'un établissement retient pour un usage (US-636, ADR-0242) : une donnée de paramétrage,
 * jamais une condition du code métier. Une voie rendue est toujours offerte sur cette plateforme.
 */
@FunctionalInterface
public interface VoiesDeSignatureRetenues {

    VoieDeSignature retenue(IdentifiantEtablissement etablissement, UsageDeSignature usage);

    /** Aucun paramètre : chaque usage s'en remet à la configuration de la plateforme, comme avant US-636. */
    static VoiesDeSignatureRetenues selonLaPlateforme() {
        return (etablissement, usage) -> VoieDeSignature.SELON_LA_PLATEFORME;
    }
}
