package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Port de lecture du milieu de vie d'un usager à un jour donné, offert à la planification (addenda 1, Q15; critère
 * 5.2; ADR-0172) : le lieu d'intervention par défaut est l'adresse du milieu où l'usager vit ce jour-là. Pas un
 * cas d'utilisation : c'est l'appelant qui exige ses droits sur l'usager et journalise sa lecture.
 */
public interface MilieuxDeVieEnVigueur {

    /** Le milieu où l'usager vit ce jour-là, s'il est déclaré. */
    Optional<LieuDeVie> le(ContexteAutorisation contexte, IdentifiantUsager usager, LocalDate jour);

    /**
     * Le milieu en clair et son adresse.
     *
     * @param milieu le type de milieu, avec la ressource ou la précision qui le nomme
     * @param depuis le premier jour où l'usager y vit
     */
    record LieuDeVie(String milieu, String adresse, LocalDate depuis) {

        public LieuDeVie {
            if (milieu == null || adresse == null || depuis == null) {
                throw new RegleMetierViolee("refus.domaine.usager.lieu-de-vie-milieu-adresse-depuis",
                        "Un lieu de vie se dit par son milieu, son adresse et le jour depuis lequel il vaut.");
            }
        }
    }
}
