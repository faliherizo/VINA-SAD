package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.OperationDEffacement;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.Relation;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.TableAEffacer;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.SgbdNonPrisEnCharge;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * Ce que l'effacement d'une destruction dit dans la langue du SGBD servi (FONC-S06, FONC-S07; US-609-g, ADR-0229) :
 * l'annonce de la destruction à la base, le catalogue des clés étrangères, et l'effacement d'un lot avec le nombre de
 * lignes et l'empreinte SHA-256 de leur contenu.
 *
 * <p>Le plan, l'ordre des lots, le recomptage et le journal restent communs ({@link EffaceurDeDonneesJdbc}). Une
 * implantation par SGBD, choisie par la configuration ({@code telesoin.persistance.sgbd}), comme les expressions
 * analytiques : prendre en charge un SGBD de plus, c'est ajouter la sienne à la table.
 */
interface EffacementParSgbd {

    Map<Sgbd, EffacementParSgbd> IMPLANTATIONS = Collections.unmodifiableMap(new EnumMap<>(Map.of(
            Sgbd.POSTGRESQL, new EffacementSurPostgres(),
            Sgbd.SQL_SERVER, new EffacementSurSqlServer())));

    /**
     * L'implantation de ce SGBD.
     *
     * @throws SgbdNonPrisEnCharge si le SGBD n'en a pas
     */
    static EffacementParSgbd pour(Sgbd sgbd) {
        return pour(sgbd, IMPLANTATIONS);
    }

    static EffacementParSgbd pour(Sgbd sgbd, Map<Sgbd, EffacementParSgbd> implantations) {
        EffacementParSgbd effacement = implantations.get(sgbd);
        if (effacement == null) {
            throw new SgbdNonPrisEnCharge(sgbd.nomDeConfiguration());
        }
        return effacement;
    }

    /**
     * Annonce à la base la destruction exécutée ({@code :instruction}, son identifiant en texte), et rend l'annonce
     * relue : la base vérifie elle-même ce qu'elle ouvre (Liquibase 051 et 131; 304 sur SQL Server).
     */
    String annonce();

    /** Retire l'annonce, et rend un texte vide. */
    String retraitDeLAnnonce();

    /**
     * Les clés étrangères à une seule colonne du schéma courant, aux colonnes {@code table_fille}, {@code colonne},
     * {@code table_parente} et {@code colonne_parente}. Aucun paramètre.
     */
    String relations();

    /**
     * Efface un lot de {@link OrdreDeDestruction} : une table, ou des tables qui se désignent mutuellement.
     *
     * @return une opération par table du lot, avec le nombre de lignes effacées et l'empreinte de leur contenu
     */
    List<OperationDEffacement> effacer(NamedParameterJdbcTemplate jdbc, List<TableAEffacer> lot,
                                       List<Relation> relations, MapSqlParameterSource parametres);

    /* Les noms viennent du catalogue de la base, non de l'appelant; on les cite quand même. */
    static String cite(String identifiant) {
        return '"' + identifiant.replace("\"", "\"\"") + '"';
    }
}
