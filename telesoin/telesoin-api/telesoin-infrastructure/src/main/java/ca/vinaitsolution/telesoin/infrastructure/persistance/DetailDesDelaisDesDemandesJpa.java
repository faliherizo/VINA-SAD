package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.DetailOffert;
import ca.vinaitsolution.telesoin.domain.rapport.DetailsDesRapports;
import ca.vinaitsolution.telesoin.domain.rapport.LigneDeDetail;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.SourceDuDetail;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Détail des délais des demandes (critère 11.2 du Devis, ADR-0034; ADR-0229) : les demandes qu'une ligne du rapport
 * compte, avec la date du jalon et le délai de chacune.
 *
 * <p>Mêmes faits et mêmes filtres que {@link DelaisDesDemandesJpa} — période de réception, territoire du portefeuille,
 * libellé du service tel que le rapport l'affiche, territoire de la ligne —, puis le jalon de l'intervalle choisi,
 * atteint. La requête est fixe : l'intervalle choisit l'un de trois jalons écrits ici, et les valeurs de la ligne ne
 * sont que des paramètres liés.
 */
@Repository
public class DetailDesDelaisDesDemandesJpa implements SourceDuDetail {

    private static final Map<String, DemandesDesRapportsRepository.Jalon> JALONS = Map.of(
            "RECEPTION_ASSIGNATION", new DemandesDesRapportsRepository.Jalon("ASSIGNATION", true, ""),
            "RECEPTION_PREMIERE_INTERVENTION", new DemandesDesRapportsRepository.Jalon("PREMIERE_INTERVENTION",
                    false, ""),
            "RECEPTION_PRISE_EN_CHARGE", new DemandesDesRapportsRepository.Jalon("TRANSITION", false, "EN_COURS"));

    private final DemandesDesRapportsRepository demandes;

    public DetailDesDelaisDesDemandesJpa(DemandesDesRapportsRepository demandes) {
        this.demandes = demandes;
    }

    @Override
    public DetailOffert offert() {
        return DetailsDesRapports.DELAIS_DES_DEMANDES;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                      Map<String, String> ligne, PorteeDeLecture portee) {
        DemandesDesRapportsRepository.Jalon jalon = Optional.ofNullable(JALONS.get(ligne.get("intervalle")))
                .orElseThrow(() -> new RegleMetierViolee("refus.infrastructure.persistance.intervalle-inconnu-attendu",
                        "Intervalle inconnu : « {{ligne}} »; attendu : {{jalons}}.",
                        ParametreDeRefus.texte("ligne", String.valueOf(ligne.get("intervalle"))),
                        ParametreDeRefus.texte("jalons", String.valueOf(JALONS.keySet()))));
        if (LectureDuDetail.neVoitRien(portee)) {
            return List.of();
        }
        DemandesDesRapportsRepository.Periode periode = new DemandesDesRapportsRepository.Periode(
                contexte.etablissement().code(), portefeuille.debut(), portefeuille.fin(),
                Objects.toString(portefeuille.codeTerritoire(), ""));
        DemandesDesRapportsRepository.LigneVisee visee = new DemandesDesRapportsRepository.LigneVisee(
                ligne.get("service"), ligne.get("territoire"), portee.limiteeAuxEquipes(),
                ClauseInJamaisVide.ouAucune(portee.equipes().stream().map(IdentifiantEquipe::valeur).toList()));
        return demandes.detailDesDelais(periode, visee, jalon, LectureDuDetail.plafond()).stream()
                .map(lue -> new LigneDeDetail(lue.identifiant().toString(), new IdentifiantUsager(lue.usager()),
                        LectureDuDetail.equipe(lue.equipe()), List.of(lue.recueA().toString(), lue.jalonA().toString(),
                        heures(Duration.between(lue.recueA(), lue.jalonA()))))).toList();
    }

    /** Même arrondi que {@code StatistiquesDeDelais} : le détail additionné redonne la moyenne affichée. */
    private static String heures(Duration delai) {
        return BigDecimal.valueOf(delai.toSeconds()).divide(BigDecimal.valueOf(3600), 1, RoundingMode.HALF_UP)
                .toPlainString();
    }
}
