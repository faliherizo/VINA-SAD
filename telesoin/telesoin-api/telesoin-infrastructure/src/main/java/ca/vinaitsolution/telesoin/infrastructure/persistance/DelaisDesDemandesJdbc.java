package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.StatistiquesDeDelais;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Lignes du rapport des délais des demandes (critère 2.3 du Devis, ADR-0029) : pour les demandes
 * reçues sur la période — et sur le territoire, si le portefeuille en nomme un —, le premier de chaque
 * jalon est lu à l'historique, en base; moyenne, médiane et percentiles se calculent ensuite par
 * service et par territoire ({@link StatistiquesDeDelais}).
 *
 * <p>Les jalons sont ceux que lit aussi l'écran d'une demande (JalonsDeLaDemande) : première assignation
 * à un intervenant, première intervention déclarée, première arrivée dans un état « en cours ».
 */
@Component
public class DelaisDesDemandesJdbc {

    /** Les trois intervalles, dans l'ordre où le rapport les présente. */
    private static final List<String> INTERVALLES = List.of("RECEPTION_ASSIGNATION",
            "RECEPTION_PREMIERE_INTERVENTION", "RECEPTION_PRISE_EN_CHARGE");

    private final NamedParameterJdbcTemplate jdbc;

    public DelaisDesDemandesJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record Demande(String service, String territoire, Instant recue, List<Optional<Instant>> jalons) {
    }

    public List<List<String>> lignes(String etablissement, PortefeuilleRapport portefeuille) {
        Map<List<String>, List<List<Duration>>> parGroupe = new LinkedHashMap<>();
        for (Demande demande : demandes(etablissement, portefeuille)) {
            List<List<Duration>> delais = parGroupe.computeIfAbsent(List.of(demande.service(), demande.territoire()),
                    cle -> List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>()));
            for (int rang = 0; rang < INTERVALLES.size(); rang++) {
                List<Duration> serie = delais.get(rang);
                demande.jalons().get(rang).ifPresent(jalon -> serie.add(Duration.between(demande.recue(), jalon)));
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

    private List<Demande> demandes(String etablissement, PortefeuilleRapport portefeuille) {
        String jalon = "(select min(e.survenue_a) from demande_evenement e where e.demande_id = d.identifiant and ";
        return jdbc.query("select coalesce(l.libelle, v.code) as service, coalesce(d.code_territoire, '') as territoire, "
                + "d.recue_a, " + jalon + "e.nature = 'ASSIGNATION' and e.apres is not null) as assignation, "
                + jalon + "e.nature = 'PREMIERE_INTERVENTION') as intervention, "
                + jalon + "e.nature = 'TRANSITION' and e.nature_etat = 'EN_COURS') as prise_en_charge "
                + "from demande_service d join valeur_referentiel v on v.id = d.service_valeur_id "
                + "left join libelle_referentiel l on l.valeur_id = v.id and l.langue = 'fr-CA' "
                + "where d.etablissement = :etablissement and d.recue_a >= :debut and d.recue_a < :fin "
                + "and (:territoire = '' or d.code_territoire = :territoire) "
                + "order by service, territoire, d.recue_a",
                new MapSqlParameterSource("etablissement", etablissement)
                        .addValue("debut", InstantsEnBase.versBase(portefeuille.debut()))
                        .addValue("fin", InstantsEnBase.versBase(portefeuille.fin()))
                        .addValue("territoire", Optional.ofNullable(portefeuille.codeTerritoire()).orElse("")),
                (ligne, rang) -> new Demande(ligne.getString("service"), ligne.getString("territoire"),
                        InstantsEnBase.lire(ligne, "recue_a"),
                        List.of(Optional.ofNullable(InstantsEnBase.lireFacultatif(ligne, "assignation")),
                                Optional.ofNullable(InstantsEnBase.lireFacultatif(ligne, "intervention")),
                                Optional.ofNullable(InstantsEnBase.lireFacultatif(ligne, "prise_en_charge")))));
    }
}
