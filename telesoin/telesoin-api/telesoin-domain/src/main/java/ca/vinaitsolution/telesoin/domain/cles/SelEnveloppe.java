package ca.vinaitsolution.telesoin.domain.cles;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * Une version du sel de pseudonymisation d'un établissement, enveloppée par sa clé maîtresse au coffre (ADR-0060,
 * ADR-0101) : seul le service de clés la rend lisible, et la destruction de la clé l'efface cryptographiquement.
 *
 * @param version numéro de version du sel, à partir de 1; chaque renouvellement en ajoute une
 */
public record SelEnveloppe(IdentifiantEtablissement etablissement, int version, CleEnveloppee sel, String par,
                           Instant creeA) {

    public SelEnveloppe {
        if (etablissement == null || sel == null || creeA == null) {
            throw new RegleMetierViolee("refus.domaine.cles.sel-enveloppe-nomme-etablissement-enveloppe-instant",
                    "Un sel enveloppé nomme son établissement, son enveloppe et son instant.");
        }
        if (version < 1) {
            throw new RegleMetierViolee("refus.domaine.cles.version-sel-enveloppe-commence-1",
                    "La version d'un sel enveloppé commence à 1.");
        }
        if (par == null || par.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.cles.sel-enveloppe-nomme-qui-cree",
                    "Un sel enveloppé nomme qui l'a créé.");
        }
    }
}
