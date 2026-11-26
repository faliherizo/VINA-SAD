package ca.vinaitsolution.telesoin.domain.partage;

import java.time.Instant;

/**
 * Qui a publié une version de configuration, et quand (FONC-T05).
 *
 * <p>Une version de configuration publiée ne change plus : sa signature dit à qui en demander raison.
 * Ce que la plateforme publie d'elle-même — rôles de départ semés ou réalignés sur une nouvelle
 * livraison, reprise de l'existant à la mise en service du versionnage — est signé
 * {@value #PLATEFORME}, comme les cycles de vie par défaut (DYN-08).
 *
 * @param par compte qui a publié, ou {@value #PLATEFORME}
 * @param le  instant de la publication (UTC)
 */
public record SignatureDeVersion(String par, Instant le) {

    public static final String PLATEFORME = "plateforme";

    public SignatureDeVersion {
        if (par == null || par.isBlank() || le == null) {
            throw new RegleMetierViolee("refus.domaine.partage.version-publiee-signee-quand",
                    "Une version publiée est signée : par qui, et quand.");
        }
    }

    public static SignatureDeVersion plateforme(Instant le) {
        return new SignatureDeVersion(PLATEFORME, le);
    }
}
