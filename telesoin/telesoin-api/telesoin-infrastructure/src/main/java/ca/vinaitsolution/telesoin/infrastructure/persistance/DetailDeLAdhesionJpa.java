package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.rapport.DetailOffert;
import ca.vinaitsolution.telesoin.domain.rapport.DetailsDesRapports;
import ca.vinaitsolution.telesoin.domain.rapport.LigneDeDetail;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.SourceDuDetail;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Détail de l'adhésion au protocole (US-618, critère 11.2; ADR-0229) : les occurrences attendues échues sur la période
 * qu'une ligne compte, avec leur devenir. Mêmes faits et même jointure que l'agrégat ({@code RapportRepository.adhesion}).
 */
@Repository
public class DetailDeLAdhesionJpa implements SourceDuDetail {

    private final DetailDesIndicateursRepository lectures;

    public DetailDeLAdhesionJpa(DetailDesIndicateursRepository lectures) {
        this.lectures = lectures;
    }

    @Override
    public DetailOffert offert() {
        return DetailsDesRapports.ADHESION;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                      Map<String, String> ligne, PorteeDeLecture portee) {
        if (LectureDuDetail.neVoitRien(portee)) {
            return List.of();
        }
        return lectures.adhesion(LectureDuDetail.cadre(contexte, portefeuille, portee), ligne.get("code_protocole"),
                LectureDuDetail.plafond()).stream().map(lue -> new LigneDeDetail(lue.identifiant().toString(),
                        new IdentifiantUsager(lue.usager()), LectureDuDetail.equipe(lue.equipe()),
                        List.of(lue.parametre(), LectureDuDetail.instant(lue.echeance()), lue.statut())))
                .toList();
    }
}
