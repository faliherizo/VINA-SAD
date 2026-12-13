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
 * Détail de l'utilisation de la plateforme (US-618, critère 11.2; ADR-0229) : les exécutions d'un acte journalisé sur
 * la période. Mêmes faits que l'agrégat ({@code RapportRepository.utilisation}); la colonne « clinique » de la ligne
 * découle de l'acte et ne filtre rien de plus.
 *
 * <p>L'usager qu'un acte a pu viser n'est pas montré : ce détail répond à « qui a fait quoi, quand », sous le droit
 * de consulter le journal, et non à une question sur un dossier.
 */
@Repository
public class DetailDeLUtilisationJpa implements SourceDuDetail {

    private final DetailDesIndicateursRepository lectures;

    public DetailDeLUtilisationJpa(DetailDesIndicateursRepository lectures) {
        this.lectures = lectures;
    }

    @Override
    public DetailOffert offert() {
        return DetailsDesRapports.UTILISATION;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                      Map<String, String> ligne, PorteeDeLecture portee) {
        return lectures.utilisation(LectureDuDetail.cadre(contexte, portefeuille, portee), ligne.get("acte"),
                        LectureDuDetail.plafond()).stream().map(lue -> LigneDeDetail.anonyme(lue.identifiant().toString(), List.of(
                        LectureDuDetail.instant(lue.survenuA()), lue.auteur(), String.valueOf(lue.reussi()),
                        String.valueOf(lue.dureeMillisecondes()), Objects.toString(lue.provenance(), ""))))
                .toList();
    }
}
