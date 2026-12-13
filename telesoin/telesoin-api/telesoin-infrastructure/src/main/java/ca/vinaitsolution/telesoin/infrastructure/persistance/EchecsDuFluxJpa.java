package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.application.analytique.EchecsDuFlux;
import java.time.Instant;
import java.util.List;

/**
 * Échecs du flux analytique partagés par toutes les instances de l'API, en base (Devis 17.5, critère 11.3; ADR-0210;
 * ADR-0229).
 *
 * <p>Une ligne par échec, sous l'empreinte du compte : deux instances qui refusent au même instant le même compte
 * ajoutent deux lignes, et chacune voit les deux. Chaque échec noté efface ceux qui sont sortis de la fenêtre, toutes
 * clés confondues : la table ne retient jamais plus que la fenêtre du frein.
 */
public class EchecsDuFluxJpa implements EchecsDuFlux {

    private final EchecsDuFluxRepository echecs;

    public EchecsDuFluxJpa(EchecsDuFluxRepository echecs) {
        this.echecs = echecs;
    }

    @Override
    public void noter(String cle, Instant moment, Instant limite) {
        echecs.deleteSortisDeLaFenetre(limite);
        echecs.noter(cle, moment);
    }

    @Override
    public List<Instant> depuis(String cle, Instant limite) {
        return echecs.depuis(cle, limite);
    }

    @Override
    public void effacer(String cle) {
        echecs.deleteDuCompte(cle);
    }
}
