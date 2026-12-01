package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * Clé du destinataire enregistrée par l'administration d'un établissement : la plus récente est en vigueur, les
 * précédentes restent au registre, en ajout seul (ADR-0083).
 */
public record CleEnregistree(IdentifiantEtablissement etablissement, CleDuDestinataire cle, String enregistreePar,
                             Instant enregistreeA) {

    public CleEnregistree {
        if (etablissement == null || cle == null || enregistreeA == null) {
            throw new RegleMetierViolee("refus.domaine.donnees.cle-enregistree-porte-etablissement-cle-date",
                    "Une clé enregistrée porte son établissement, la clé et sa date.");
        }
        if (enregistreePar == null || enregistreePar.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.donnees.cle-enregistree-porte-compte-qui-enregistree",
                    "Une clé enregistrée porte le compte qui l'a enregistrée.");
        }
    }
}
