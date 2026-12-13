package ca.vinaitsolution.telesoin.domain.communication.sonnerie;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * Un appareil inscrit pour sonner aux appels d'un dossier (US-634, ADR-0251) : celui de l'usager, ou celui d'un proche
 * qui l'accompagne. Le dossier est retenu à l'inscription; le droit d'y sonner, lui, se relit à chaque sonnerie
 * ({@link RegleDeSonnerie}).
 *
 * @param utilisateur la personne connectée qui a inscrit l'appareil
 * @param usager      le dossier dont les appels font sonner l'appareil
 */
public record AppareilDeSonnerie(IdentifiantEtablissement etablissement, String utilisateur, IdentifiantUsager usager,
                                 JetonDeSonnerie jeton, Instant enregistreLe) {

    public AppareilDeSonnerie {
        if (etablissement == null || usager == null || jeton == null || enregistreLe == null) {
            throw new RegleMetierViolee("refus.domaine.communication.appareil-de-sonnerie-incomplet",
                    "Un appareil de sonnerie nomme son établissement, son dossier, son jeton et sa date.");
        }
        if (utilisateur == null || utilisateur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.communication.appareil-de-sonnerie-sans-personne",
                    "Un appareil de sonnerie s'inscrit au nom d'une personne connectée.");
        }
    }

    /** Vrai si l'appareil appartient à l'usager du dossier lui-même. */
    public boolean estCeluiDeLUsager() {
        return utilisateur.equals(usager.toString());
    }
}
