package ca.vinaitsolution.telesoin.domain.suivi;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Protocole de télésurveillance d'un épisode, dans la version publiée retenue à l'ouverture.
 *
 * <p>Facultatif depuis l'addenda no 1 (ADR-0166) : un épisode sans protocole est une prise en charge du soutien à
 * domicile, qui ne produit aucune occurrence attendue.
 */
public record ProtocoleDuSuivi(String code, int version) {

    public ProtocoleDuSuivi {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.suivi.protocole-du-suivi-porte-son-code",
                    "Un protocole de suivi porte son code.");
        }
        if (version < 1) {
            throw new RegleMetierViolee("refus.domaine.suivi.version-protocole-rattachee-episode-obligatoire",
                    "La version du protocole rattaché à l'épisode est obligatoire.");
        }
    }
}
