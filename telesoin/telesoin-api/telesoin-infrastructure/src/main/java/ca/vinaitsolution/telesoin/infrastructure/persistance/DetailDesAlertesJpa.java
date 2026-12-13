package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.rapport.DetailOffert;
import ca.vinaitsolution.telesoin.domain.rapport.DetailsDesRapports;
import ca.vinaitsolution.telesoin.domain.rapport.LigneDeDetail;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.SourceDuDetail;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Détail des alertes et délais de prise en charge (US-618, critère 11.2; ADR-0229) : les alertes d'un niveau générées
 * sur la période, avec leur prise en charge. Mêmes faits que l'agrégat ({@code RapportRepository.alertesParNiveau}); le
 * délai est en minutes entières, calculé ici et non en base, comme celui dont la ligne prend la médiane.
 */
@Repository
public class DetailDesAlertesJpa implements SourceDuDetail {

    private final DetailDesIndicateursRepository lectures;

    public DetailDesAlertesJpa(DetailDesIndicateursRepository lectures) {
        this.lectures = lectures;
    }

    @Override
    public DetailOffert offert() {
        return DetailsDesRapports.ALERTES;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                      Map<String, String> ligne, PorteeDeLecture portee) {
        if (LectureDuDetail.neVoitRien(portee)) {
            return List.of();
        }
        return lectures.alertes(LectureDuDetail.cadre(contexte, portefeuille, portee), ligne.get("niveau"),
                LectureDuDetail.plafond()).stream().map(DetailDesAlertesJpa::ligne).toList();
    }

    private static LigneDeDetail ligne(DetailDesIndicateursRepository.AlerteLue lue) {
        String delai = lue.priseEnChargeA() == null ? ""
                : String.valueOf(Duration.between(lue.genereeA(), lue.priseEnChargeA()).toMinutes());
        return new LigneDeDetail(lue.identifiant().toString(), new IdentifiantUsager(lue.usager()),
                LectureDuDetail.equipe(lue.equipe()), List.of(lue.genereeA().toString(), lue.etat(),
                LectureDuDetail.instant(lue.priseEnChargeA()), delai, String.valueOf(lue.fauxPositif())));
    }
}
