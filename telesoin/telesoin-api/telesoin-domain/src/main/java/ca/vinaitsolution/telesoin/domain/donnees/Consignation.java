package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/** Inscription d'une demande au registre : par qui, quand, pour quel établissement. */
public record Consignation(UUID identifiant, IdentifiantEtablissement etablissement, String par, Instant a) {

    public Consignation {
        if (identifiant == null || etablissement == null || a == null) {
            throw new RegleMetierViolee("refus.domaine.donnees.demande-consignee-porte-identifiant-etablissement-date",
                    "Une demande consignée porte un identifiant, un établissement et une date.");
        }
        if (par == null || par.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.donnees.demande-consignee-nomme-compte-qui-inscrite",
                    "Une demande consignée nomme le compte qui l'a inscrite.");
        }
    }
}
