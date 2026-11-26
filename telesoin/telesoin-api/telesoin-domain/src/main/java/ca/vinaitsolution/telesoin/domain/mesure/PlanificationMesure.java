package ca.vinaitsolution.telesoin.domain.mesure;

import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.time.Duration;
import java.time.Instant;

/**
 * Ce que le protocole attend : quel paramètre, pour quel usager, à quelle échéance et avec quelle
 * tolérance. Objet valeur immuable, extrait de {@link MesureAttendue} pour éviter une fabrique à
 * six paramètres.
 */
public record PlanificationMesure(
        IdentifiantUsager usager,
        IdentifiantEtablissement etablissement,
        Parametre parametre,
        Instant echeance,
        Duration tolerance,
        int numeroVersionProtocole) {

    public PlanificationMesure {
        if (usager == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.mesure.planification-porte-toujours-son-usager-son",
                    "Une planification porte toujours son usager et son établissement.");
        }
        if (parametre == null || echeance == null) {
            throw new RegleMetierViolee("refus.domaine.mesure.planification-porte-toujours-parametre-echeance",
                    "Une planification porte toujours un paramètre et une échéance.");
        }
        if (tolerance == null || tolerance.isNegative()) {
            throw new RegleMetierViolee("refus.domaine.mesure.tolerance-occurrence-attendue-peut-etre-negative",
                    "La tolérance d'une occurrence attendue ne peut pas être négative.");
        }
    }

    /** Fenêtre de tolérance centrée sur l'échéance. */
    public FenetreTemporelle fenetre() {
        return new FenetreTemporelle(echeance.minus(tolerance), echeance.plus(tolerance));
    }
}
