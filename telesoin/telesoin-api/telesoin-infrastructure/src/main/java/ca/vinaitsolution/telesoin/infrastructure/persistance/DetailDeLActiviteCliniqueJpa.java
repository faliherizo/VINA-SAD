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
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Détail de l'activité clinique par équipe (US-618, critère 11.2; ADR-0229) : les interventions consignées qu'une ligne
 * compte.
 *
 * <p>Mêmes faits et même jointure que l'agrégat ({@code RapportRepository.activiteClinique}) — la note, l'épisode de
 * son usager, le type de l'intervention, la période de réalisation —, pour que la liste redonne le nombre de la
 * ligne; l'équipe de la ligne est celle de l'épisode, « SANS_EQUIPE » s'il n'en a pas. L'équipe se compare comme un
 * identifiant, non comme un texte : la ligne l'écrit en minuscules sous PostgreSQL, en majuscules sous SQL Server.
 */
@Repository
public class DetailDeLActiviteCliniqueJpa implements SourceDuDetail {

    static final String SANS_EQUIPE = "SANS_EQUIPE";

    private final DetailDesIndicateursRepository lectures;

    public DetailDeLActiviteCliniqueJpa(DetailDesIndicateursRepository lectures) {
        this.lectures = lectures;
    }

    @Override
    public DetailOffert offert() {
        return DetailsDesRapports.ACTIVITE_CLINIQUE;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                      Map<String, String> ligne, PorteeDeLecture portee) {
        Optional<DetailDesIndicateursRepository.ActiviteVisee> visee = visee(ligne);
        if (LectureDuDetail.neVoitRien(portee) || visee.isEmpty()) {
            return List.of();
        }
        return lectures.activiteClinique(LectureDuDetail.cadre(contexte, portefeuille, portee), visee.get(),
                LectureDuDetail.plafond()).stream().map(lue -> new LigneDeDetail(lue.identifiant().toString(),
                        new IdentifiantUsager(lue.usager()), LectureDuDetail.equipe(lue.equipe()),
                        List.of(LectureDuDetail.instant(lue.realiseeA()), String.valueOf(lue.dureeMinutes()))))
                .toList();
    }

    private static Optional<DetailDesIndicateursRepository.ActiviteVisee> visee(Map<String, String> ligne) {
        String equipe = ligne.get("equipe");
        String type = ligne.get("type_intervention");
        if (SANS_EQUIPE.equals(equipe)) {
            return Optional.of(new DetailDesIndicateursRepository.ActiviteVisee(true, ClauseInJamaisVide.AUCUN, type));
        }
        return LectureDuDetail.identifiant(equipe)
                .map(choisie -> new DetailDesIndicateursRepository.ActiviteVisee(false, choisie, type));
    }
}
