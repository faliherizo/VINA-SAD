package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.rapport.DemandeEnAttente;
import ca.vinaitsolution.telesoin.domain.rapport.DemandeEnAttente.Regroupement;
import ca.vinaitsolution.telesoin.domain.rapport.FaitsDesDemandesEnAttente;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Faits des demandes pour les indicateurs d'attente d'un premier service (addenda 1, Q33; ADR-0175), relus des
 * demandes et de leur historique (Liquibase 076, ADR-0029) — mêmes jalons que le rapport des délais (critère 2.3).
 *
 * <p>La première intervention et la clôture sont les premiers événements de leur nature; la priorité à la fin de la
 * période est la dernière priorisation survenue avant elle, sinon la priorité d'avant la première priorisation qui
 * la suit, sinon la priorité courante; l'inscription en liste est celle qui court à la fin de la période (critère
 * 2.5). Libellés en français, comme les autres rapports. La requête est fixe : la période et le territoire n'en sont
 * que des paramètres liés.
 */
@Component
public class FaitsDesDemandesEnAttenteJdbc implements FaitsDesDemandesEnAttente {

    private static final String EVENEMENT = "from demande_evenement e where e.demande_id = d.identifiant and ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;
    private final String requete;

    public FaitsDesDemandesEnAttenteJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
        this.requete = requete(dialecte);
    }

    private static String requete(DialecteSql dialecte) {
        return "select * from (select d.identifiant, d.usager_id, d.equipe_id, d.recue_a, "
                + "vp.id as programme_id, coalesce(lp.libelle, vp.code) as programme, "
                + "vs.id as service_id, coalesce(ls.libelle, vs.code) as service, "
                + "pr.id as priorite_id, coalesce(lpr.libelle, pr.code) as priorite, "
                + "(select min(e.survenue_a) " + EVENEMENT + "e.nature = 'PREMIERE_INTERVENTION') as premier_service_a, "
                + "(select min(e.survenue_a) " + EVENEMENT + "e.nature = 'TRANSITION' "
                + "and e.nature_etat in ('FERMEE', 'REFUSEE', 'ANNULEE')) as close_a, "
                + "exists (select 1 from liste_attente_inscription i where i.demande_id = d.identifiant "
                + "and i.inscrite_a < :fin and (i.sortie_a is null or i.sortie_a >= :fin)) as inscrite "
                + "from demande_service d "
                + "join valeur_referentiel vs on vs.id = d.service_valeur_id "
                + "left join libelle_referentiel ls on ls.valeur_id = vs.id and ls.langue = 'fr-CA' "
                + "left join valeur_referentiel vp on vp.id = d.programme_valeur_id "
                + "left join libelle_referentiel lp on lp.valeur_id = vp.id and lp.langue = 'fr-CA' "
                + "join valeur_referentiel pr on pr.id = coalesce("
                + "(select cast(e.apres as uuid) " + EVENEMENT + "e.nature = 'PRIORISATION' and e.survenue_a < :fin "
                + "order by e.survenue_a desc, e.rang desc " + dialecte.limiter("1") + "), "
                + "(select cast(e.avant as uuid) " + EVENEMENT + "e.nature = 'PRIORISATION' and e.survenue_a >= :fin "
                + "order by e.survenue_a, e.rang " + dialecte.limiter("1")
                + "), d.priorite_valeur_id) "
                + "left join libelle_referentiel lpr on lpr.valeur_id = pr.id and lpr.langue = 'fr-CA' "
                + "where d.etablissement = :etablissement and d.recue_a < :fin "
                + "and (:territoire = '' or d.code_territoire = :territoire)) faits "
                + "where premier_service_a >= :debut "
                + "or (premier_service_a is null and (close_a is null or close_a >= :debut)) "
                + "order by recue_a, identifiant";
    }

    @Override
    @Transactional(readOnly = true)
    public List<DemandeEnAttente> faits(ContexteAutorisation contexte, PortefeuilleRapport portefeuille) {
        return jdbc.query(requete, new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("debut", InstantsEnBase.versBase(portefeuille.debut()))
                        .addValue("fin", InstantsEnBase.versBase(portefeuille.fin()))
                        .addValue("territoire", Optional.ofNullable(portefeuille.codeTerritoire()).orElse("")),
                (ligne, rang) -> new DemandeEnAttente(dialecte.lireUuid(ligne, "identifiant"),
                        new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                        new IdentifiantEquipe(dialecte.lireUuid(ligne, "equipe_id")),
                        regroupement(ligne, "programme"), regroupement(ligne, "service"),
                        regroupement(ligne, "priorite"), InstantsEnBase.lire(ligne, "recue_a"),
                        InstantsEnBase.lireFacultatif(ligne, "premier_service_a"),
                        InstantsEnBase.lireFacultatif(ligne, "close_a"), ligne.getBoolean("inscrite")));
    }

    /** Un programme absent se lit comme un regroupement sans valeur : la demande ne compte dans aucun programme. */
    private Regroupement regroupement(ResultSet ligne, String colonne) throws SQLException {
        UUID valeur = dialecte.lireUuid(ligne, colonne + "_id");
        return new Regroupement(valeur == null ? null : new IdentifiantValeur(valeur), ligne.getString(colonne));
    }
}
