package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Devis 20.3 — un moteur d'IA déclaré traité hors du Canada n'est ni offert, ni retenu, ni sollicité.
 *
 * <p>Levée au démarrage par la déclaration des moteurs offerts : une plateforme configurée sur un tel
 * moteur ne démarre pas, plutôt que de servir en attendant qu'on s'en aperçoive.
 */
public class MoteurHorsDuCanada extends RegleMetierViolee {
    public MoteurHorsDuCanada(String message) {
        super(message);
    }
}
