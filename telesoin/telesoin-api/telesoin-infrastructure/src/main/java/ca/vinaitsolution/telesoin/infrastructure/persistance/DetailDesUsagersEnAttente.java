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
 * Détail des usagers en attente d'un premier service (addenda 1, Q33; ADR-0175) : le domaine relit les demandes que la
 * ligne compte, des mêmes faits que le rapport, bornées à la portée d'équipe.
 */
@Component
public class DetailDesUsagersEnAttente implements SourceDuDetail {

    private final IndicateursDAttenteDeLEtablissement attente;

    public DetailDesUsagersEnAttente(IndicateursDAttenteDeLEtablissement attente) {
        this.attente = attente;
    }

    @Override
    public DetailOffert offert() {
        return DetailsDesRapports.USAGERS_EN_ATTENTE;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                      Map<String, String> ligne, PorteeDeLecture portee) {
        return attente.detail(contexte, portefeuille, ligne, portee);
    }
}
