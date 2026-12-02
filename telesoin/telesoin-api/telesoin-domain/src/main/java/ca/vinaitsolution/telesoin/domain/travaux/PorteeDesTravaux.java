package ca.vinaitsolution.telesoin.domain.travaux;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Set;

/**
 * Ce que des travaux touchent (ADR-0187) : toute la plateforme, ou des établissements nommés. Une portée vide
 * n'existe pas — des travaux qui ne touchent personne n'ont pas à être annoncés.
 */
public record PorteeDesTravaux(boolean touteLaPlateforme, Set<IdentifiantEtablissement> etablissements) {

    public PorteeDesTravaux {
        etablissements = touteLaPlateforme || etablissements == null ? Set.of() : Set.copyOf(etablissements);
        if (!touteLaPlateforme && etablissements.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.travaux.portee-vide",
                    "Des travaux touchent toute la plateforme ou au moins un établissement.");
        }
    }

    public static PorteeDesTravaux deTouteLaPlateforme() {
        return new PorteeDesTravaux(true, Set.of());
    }

    public static PorteeDesTravaux des(Set<IdentifiantEtablissement> etablissements) {
        return new PorteeDesTravaux(false, etablissements);
    }

    public boolean touche(IdentifiantEtablissement etablissement) {
        return touteLaPlateforme || etablissements.contains(etablissement);
    }
}
