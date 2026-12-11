package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.rapport.DetailOffert;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

/**
 * Ce que partagent les sources JDBC du détail des indicateurs (critère 11.2, US-618, ADR-0220) : les paramètres liés
 * communs — établissement, période, portée d'équipe, plafond — et la lecture des colonnes que chaque requête rend.
 *
 * <p>La portée d'équipe se traduit toujours par la même clause, {@code (:limitee = :non or <équipe> in (:equipes))} :
 * une équipe absente n'est jamais dans la liste, si bien qu'un élément sans équipe responsable n'est montré qu'à qui
 * lit tout l'établissement.
 */
final class LectureDuDetail {

    private LectureDuDetail() {
    }

    /** Les paramètres liés que toute requête du détail reçoit. */
    static MapSqlParameterSource parametres(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                            PorteeDeLecture portee) {
        return new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("debut", InstantsEnBase.versBase(portefeuille.debut()))
                .addValue("fin", InstantsEnBase.versBase(portefeuille.fin()))
                .addValue("limitee", portee.limiteeAuxEquipes())
                .addValue("non", false)
                .addValue("equipes", equipes(portee))
                .addValue("plafond", DetailOffert.LIGNES_AU_PLUS + 1);
    }

    /** Une portée limitée à aucune équipe ne voit rien : la base n'a pas à être interrogée. */
    static boolean neVoitRien(PorteeDeLecture portee) {
        return portee.limiteeAuxEquipes() && portee.equipes().isEmpty();
    }

    /**
     * Les équipes de la portée; une liste vide ne s'écrit pas « in () » : un identifiant qui ne désigne aucune équipe
     * la complète — il n'est lu que si la portée est limitée, et elle ne l'est jamais vide quand la requête part.
     */
    private static List<UUID> equipes(PorteeDeLecture portee) {
        List<UUID> equipes = new ArrayList<>(portee.equipes().stream().map(IdentifiantEquipe::valeur).toList());
        equipes.add(new UUID(0, 0));
        return equipes;
    }

    static IdentifiantUsager usager(DialecteSql dialecte, ResultSet lue) throws SQLException {
        return new IdentifiantUsager(dialecte.lireUuid(lue, "usager_id"));
    }

    static IdentifiantEquipe equipe(DialecteSql dialecte, ResultSet lue) throws SQLException {
        return Optional.ofNullable(dialecte.lireUuid(lue, "equipe_id")).map(IdentifiantEquipe::new).orElse(null);
    }

    /** Un instant en ISO 8601 (UTC), ou vide s'il manque. */
    static String instant(ResultSet lue, String colonne) throws SQLException {
        return Optional.ofNullable(InstantsEnBase.lireFacultatif(lue, colonne)).map(Instant::toString).orElse("");
    }
}
