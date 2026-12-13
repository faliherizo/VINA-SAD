package ca.vinaitsolution.telesoin.domain.communication.sonnerie;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Le jeton par lequel une voie de sonnerie joint un appareil (US-634, ADR-0251). Il désigne l'appareil, jamais la
 * personne, et n'est jamais affiché ni journalisé en entier.
 */
public record JetonDeSonnerie(VoieDeSonnerie voie, String valeur) {

    public JetonDeSonnerie {
        if (voie == null) {
            throw new RegleMetierViolee("refus.domaine.communication.jeton-de-sonnerie-nomme-sa-voie",
                    "Un jeton de sonnerie nomme sa voie : APNS_VOIP ou FCM.");
        }
        if (!voie.admet(valeur)) {
            throw new RegleMetierViolee("refus.domaine.communication.jeton-de-sonnerie-hors-format",
                    "Ce jeton de sonnerie n'est pas au format de sa voie.");
        }
    }

    /** Les huit derniers caractères : de quoi reconnaître l'appareil dans un journal sans livrer le jeton. */
    public String apercu() {
        return "…" + valeur.substring(valeur.length() - 8);
    }

    @Override
    public String toString() {
        return voie + ":" + apercu();
    }
}
