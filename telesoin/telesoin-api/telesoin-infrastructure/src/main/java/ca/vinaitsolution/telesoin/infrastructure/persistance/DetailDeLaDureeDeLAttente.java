package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.rapport.DetailOffert;
import ca.vinaitsolution.telesoin.domain.rapport.DetailsDesRapports;
import ca.vinaitsolution.telesoin.domain.rapport.LigneDeDetail;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.SourceDuDetail;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Détail de la durée de l'attente d'un premier service (US-618, critère 11.2) : les demandes en cours à la fin de la
 * période, ou servies dans la période, qu'une ligne mesure — des mêmes faits que le rapport, bornées à la portée.
 */
@Component
public class DetailDeLaDureeDeLAttente implements SourceDuDetail {

    private final IndicateursDAttenteDeLEtablissement attente;

    public DetailDeLaDureeDeLAttente(IndicateursDAttenteDeLEtablissement attente) {
        this.attente = attente;
    }

    @Override
    public DetailOffert offert() {
        return DetailsDesRapports.DUREE_ATTENTE;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                      Map<String, String> ligne, PorteeDeLecture portee) {
        return attente.detailDeLaDuree(contexte, portefeuille, ligne, portee);
    }
}
