package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Une tentative d'authentification sur un identifiant qu'aucun compte ne porte (Devis 18.13, 16.13; US-474,
 * ADR-0130), telle que le registre d'exploitation la rend : jamais l'identifiant saisi, seulement son empreinte
 * HMAC-SHA256 sous la clé de la base — qui rapproche les tentatives répétées sans permettre de le retrouver.
 *
 * @param repetitions les tentatives de la même période qui portent la même empreinte, celle-ci comprise : un
 *                    nombre élevé signale un essai systématique sur un même identifiant
 */
public record TentativeSurCompteInconnu(UUID identifiant, Instant survenueA, String empreinte, String voie,
                                        long repetitions) {

    private static final Pattern HMAC_SHA_256 = Pattern.compile("[0-9a-f]{64}");

    public TentativeSurCompteInconnu {
        if (identifiant == null || survenueA == null || voie == null || voie.isBlank() || repetitions < 1
                || empreinte == null || !HMAC_SHA_256.matcher(empreinte).matches()) {
            throw new RegleMetierViolee("refus.domaine.identite.tentative-inconnue-complete",
                    "Une tentative sur compte inconnu porte son identifiant, son instant, l'empreinte de "
                            + "l'identifiant saisi, sa voie et au moins une répétition.");
        }
    }
}
