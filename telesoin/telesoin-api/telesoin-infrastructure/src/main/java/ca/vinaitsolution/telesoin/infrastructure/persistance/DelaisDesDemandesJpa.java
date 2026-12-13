package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.StatistiquesDeDelais;
import java.text.Collator;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lignes du rapport des délais des demandes (critère 2.3 du Devis, ADR-0029; ADR-0229) : pour les demandes reçues sur
 * la période — et sur le territoire, si le portefeuille en nomme un —, le premier de chaque jalon est lu à
 * l'historique, en base; moyenne, médiane et percentiles se calculent ensuite par service et par territoire
 * ({@link StatistiquesDeDelais}), en Java, donc à l'identique sur les deux SGBD.
 *
 * <p>Les jalons sont ceux que lit aussi l'écran d'une demande (JalonsDeLaDemande) : première assignation à un
 * intervenant, première intervention déclarée, première arrivée dans un état « en cours ».
 *
 * <p>Les groupes se rangent par service puis par territoire, selon l'ordre alphabétique français : rangés en base, ils
 * suivraient la collation de chaque SGBD, qui ne place pas partout de la même façon majuscules, accents et espaces.
 */
@Component
public class DelaisDesDemandesJpa {

    /** Les trois intervalles, dans l'ordre où le rapport les présente. */
    private static final List<String> INTERVALLES = List.of("RECEPTION_ASSIGNATION",
            "RECEPTION_PREMIERE_INTERVENTION", "RECEPTION_PRISE_EN_CHARGE");

    private final DemandesDesRapportsRepository demandes;

    public DelaisDesDemandesJpa(DemandesDesRapportsRepository demandes) {
        this.demandes = demandes;
    }

    @Transactional(readOnly = true)
    public List<List<String>> lignes(String etablissement, PortefeuilleRapport portefeuille) {
        Map<List<String>, List<List<Duration>>> parGroupe = new TreeMap<>(ordreDesGroupes());
        for (DemandesDesRapportsRepository.DemandeEtSesJalons demande : demandes.delais(
                new DemandesDesRapportsRepository.Periode(etablissement, portefeuille.debut(), portefeuille.fin(),
                        Objects.toString(portefeuille.codeTerritoire(), "")))) {
            List<List<Duration>> delais = parGroupe.computeIfAbsent(List.of(demande.service(), demande.territoire()),
                    cle -> List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>()));
            List<Instant> jalons = new ArrayList<>();
            jalons.add(demande.assignation());
            jalons.add(demande.premiereIntervention());
            jalons.add(demande.priseEnCharge());
            for (int rang = 0; rang < INTERVALLES.size(); rang++) {
                Instant atteint = jalons.get(rang);
                if (atteint != null) {
                    delais.get(rang).add(Duration.between(demande.recueA(), atteint));
                }
            }
        }
        List<List<String>> lignes = new ArrayList<>();
        parGroupe.forEach((groupe, delais) -> {
            for (int rang = 0; rang < INTERVALLES.size(); rang++) {
                StatistiquesDeDelais stats = StatistiquesDeDelais.de(delais.get(rang));
                lignes.add(List.of(groupe.get(0), groupe.get(1), INTERVALLES.get(rang), String.valueOf(stats.nombre()),
                        stats.moyenneHeures().toPlainString(), stats.medianeHeures().toPlainString(),
                        stats.percentile75Heures().toPlainString(), stats.percentile90Heures().toPlainString()));
            }
        });
        return lignes;
    }

    /** Service puis territoire, en français; deux textes que la collation confond se départagent par leur code. */
    private static Comparator<List<String>> ordreDesGroupes() {
        Collator francais = Collator.getInstance(Locale.CANADA_FRENCH);
        return Comparator.<List<String>, String>comparing(groupe -> groupe.get(0), francais)
                .thenComparing(groupe -> groupe.get(1), francais)
                .thenComparing(groupe -> groupe.get(0))
                .thenComparing(groupe -> groupe.get(1));
    }
}
