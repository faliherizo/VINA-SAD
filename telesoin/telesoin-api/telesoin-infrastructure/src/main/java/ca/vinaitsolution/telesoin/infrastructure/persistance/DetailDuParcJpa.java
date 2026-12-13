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
import java.util.Objects;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Détail de l'état du parc d'appareils (US-618, critère 11.2; ADR-0229) : les appareils d'une famille et d'un état.
 * Comme l'agrégat ({@code RapportRepository.parc}), un instantané de l'établissement, sans période.
 *
 * <p>Un appareil ne nomme personne : le détail dit s'il est attribué, jamais à qui — l'inventaire du parc le dit, sous
 * son propre droit.
 */
@Repository
public class DetailDuParcJpa implements SourceDuDetail {

    private final DetailDesIndicateursRepository lectures;

    public DetailDuParcJpa(DetailDesIndicateursRepository lectures) {
        this.lectures = lectures;
    }

    @Override
    public DetailOffert offert() {
        return DetailsDesRapports.PARC;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                      Map<String, String> ligne, PorteeDeLecture portee) {
        return lectures.parc(contexte.etablissement().code(), ligne.get("famille"), ligne.get("etat"),
                        LectureDuDetail.plafond())
                .stream().map(lu -> LigneDeDetail.anonyme(lu.numeroDeSerie(), List.of(lu.numeroDeSerie(),
                        Objects.toString(lu.modele(), ""), LectureDuDetail.instant(lu.entreEnParcA()),
                        String.valueOf(lu.usagerCourant() != null), String.valueOf(lu.reattributions()))))
                .toList();
    }
}
