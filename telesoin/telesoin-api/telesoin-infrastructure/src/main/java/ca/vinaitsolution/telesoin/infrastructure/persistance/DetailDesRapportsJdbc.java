package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.DepotDetailDesRapports;
import ca.vinaitsolution.telesoin.domain.rapport.DetailOffert;
import ca.vinaitsolution.telesoin.domain.rapport.LigneDeDetail;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Détail des délais des demandes (critère 11.2 du Devis, ADR-0034), et des usagers en attente d'un premier service
 * (addenda 1, Q33; ADR-0175) : les demandes qu'une ligne du rapport
 * {@link TypeRapport#DELAIS_DES_DEMANDES} compte, avec la date du jalon et le délai de chacune.
 *
 * <p>Mêmes faits et mêmes filtres que {@link DelaisDesDemandesJdbc} — période de réception, territoire
 * du portefeuille, libellé du service tel que le rapport l'affiche, territoire de la ligne —, puis le
 * jalon de l'intervalle choisi, atteint. La requête est fixe : l'intervalle choisit l'une de trois
 * expressions écrites ici, et les valeurs de la ligne ne sont que des paramètres liés.
 */
@Repository
public class DetailDesRapportsJdbc implements DepotDetailDesRapports {

    private static final String JALON = "(select min(e.survenue_a) from demande_evenement e where e.demande_id = "
            + "d.identifiant and ";
    private static final Map<String, String> JALONS = Map.of(
            "RECEPTION_ASSIGNATION", JALON + "e.nature = 'ASSIGNATION' and e.apres is not null)",
            "RECEPTION_PREMIERE_INTERVENTION", JALON + "e.nature = 'PREMIERE_INTERVENTION')",
            "RECEPTION_PRISE_EN_CHARGE", JALON + "e.nature = 'TRANSITION' and e.nature_etat = 'EN_COURS')");

    private final NamedParameterJdbcTemplate jdbc;
    private final IndicateursDAttenteDeLEtablissement attente;

    public DetailDesRapportsJdbc(NamedParameterJdbcTemplate jdbc, IndicateursDAttenteDeLEtablissement attente) {
        this.jdbc = jdbc;
        this.attente = attente;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LigneDeDetail> detail(ContexteAutorisation contexte, DetailOffert offert,
                                      PortefeuilleRapport portefeuille, Map<String, String> ligne,
                                      PorteeDeLecture portee) {
        if (offert.type() == TypeRapport.USAGERS_EN_ATTENTE_PREMIER_SERVICE) {
            // Addenda 1, Q33 (ADR-0175) : le domaine relit les demandes que la ligne compte, bornées à la portée.
            return attente.detail(contexte, portefeuille, ligne, portee);
        }
        if (offert.type() != TypeRapport.DELAIS_DES_DEMANDES) {
            throw new RegleMetierViolee("refus.infrastructure.persistance.rapport-offre-detail",
                    "Le rapport « {{offert}} » n'offre pas de détail.",
                    ParametreDeRefus.texte("offert", String.valueOf(offert.type().code())));
        }
        String jalon = Optional.ofNullable(JALONS.get(ligne.get("intervalle"))).orElseThrow(() ->
                new RegleMetierViolee("refus.infrastructure.persistance.intervalle-inconnu-attendu",
                        "Intervalle inconnu : « {{ligne}} »; attendu : {{jalons}}.",
                        ParametreDeRefus.texte("ligne", String.valueOf(ligne.get("intervalle"))),
                        ParametreDeRefus.texte("jalons", String.valueOf(JALONS.keySet()))));
        if (portee.limiteeAuxEquipes() && portee.equipes().isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource parametres = new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("debut", InstantsEnBase.versBase(portefeuille.debut()))
                .addValue("fin", InstantsEnBase.versBase(portefeuille.fin()))
                .addValue("territoirePortefeuille", Optional.ofNullable(portefeuille.codeTerritoire()).orElse(""))
                .addValue("service", ligne.get("service"))
                .addValue("territoire", ligne.get("territoire"))
                .addValue("limitee", portee.limiteeAuxEquipes())
                .addValue("equipes", equipes(portee))
                .addValue("plafond", DetailOffert.LIGNES_AU_PLUS + 1);
        return jdbc.query("select * from (select d.identifiant, d.usager_id, d.equipe_id, d.recue_a, " + jalon
                + " as jalon_a from demande_service d join valeur_referentiel v on v.id = d.service_valeur_id "
                + "left join libelle_referentiel l on l.valeur_id = v.id and l.langue = 'fr-CA' "
                + "where d.etablissement = :etablissement and d.recue_a >= :debut and d.recue_a < :fin "
                + "and (:territoirePortefeuille = '' or d.code_territoire = :territoirePortefeuille) "
                + "and coalesce(l.libelle, v.code) = :service and coalesce(d.code_territoire, '') = :territoire "
                + "and (:limitee = false or d.equipe_id in (:equipes))) detail "
                + "where jalon_a is not null order by recue_a, identifiant limit :plafond",
                parametres, (lue, rang) -> {
                    Instant recue = InstantsEnBase.lire(lue, "recue_a");
                    Instant atteint = InstantsEnBase.lire(lue, "jalon_a");
                    return new LigneDeDetail(lue.getObject("identifiant", UUID.class).toString(),
                            new IdentifiantUsager(lue.getObject("usager_id", UUID.class)),
                            new IdentifiantEquipe(lue.getObject("equipe_id", UUID.class)),
                            List.of(recue.toString(), atteint.toString(), heures(Duration.between(recue, atteint))));
                });
    }

    /**
     * Les équipes de la portée; une liste vide ne s'écrit pas « in () » : un identifiant qui ne désigne
     * aucune équipe la remplace — il n'est lu que si la portée est limitée, et elle ne l'est jamais vide ici.
     */
    private static List<UUID> equipes(PorteeDeLecture portee) {
        List<UUID> equipes = new java.util.ArrayList<>(portee.equipes().stream().map(IdentifiantEquipe::valeur).toList());
        equipes.add(new UUID(0, 0));
        return equipes;
    }

    /** Même arrondi que {@code StatistiquesDeDelais} : le détail additionné redonne la moyenne affichée. */
    private static String heures(Duration delai) {
        return BigDecimal.valueOf(delai.toSeconds()).divide(BigDecimal.valueOf(3600), 1, RoundingMode.HALF_UP)
                .toPlainString();
    }
}
