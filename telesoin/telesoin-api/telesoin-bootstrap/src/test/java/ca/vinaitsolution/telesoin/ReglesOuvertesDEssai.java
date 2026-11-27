package ca.vinaitsolution.telesoin;

import java.util.List;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Les règles par type qu'un essai publie pour ouvrir le portail d'un type (ADR-0141) : toutes les fonctions, tous les
 * renseignements, les catégories de pièces actives de l'établissement, toute heure, sans second facteur ni limite,
 * services déclarés soumis à approbation — ce que le portail offrait avant les règles par type. Un type non réglé a
 * les règles fermées : sans cette publication, le portail refuse.
 */
public final class ReglesOuvertesDEssai {

    /** L'adresse de publication des règles d'un type. */
    public static final String ADRESSE = "/api/administration/regles-des-types-de-partenaires/%s/versions";

    private ReglesOuvertesDEssai() {
    }

    /** Le corps JSON de la publication, catégories de pièces actives de l'établissement comprises. */
    public static String corps(JdbcTemplate jdbc, String etablissement) {
        List<String> categories = jdbc.queryForList("select id::text from valeur_referentiel where etablissement = ? "
                + "and type_cle = 'categorie-de-piece-jointe' and actif order by ordre", String.class, etablissement);
        String ids = categories.stream().map(id -> "\"" + id + "\"").collect(Collectors.joining(","));
        return ("{\"fonctions\":[\"ORIENTATIONS\",\"MESSAGES\",\"SIGNALEMENTS\",\"CONFIRMATION_DES_SERVICES\","
                + "\"SERVICES_DECLARES\",\"DISPONIBILITES\",\"PIECES_PARTAGEES\",\"DEPOT_DE_PIECES\"],"
                + "\"renseignements\":[\"NOM_DE_L_USAGER\",\"OBJET_DE_LA_DEMANDE\",\"MOTIF_DE_L_ORIENTATION\","
                + "\"ECHEANCE\"],\"piecesVisibles\":[%s],\"piecesDeposables\":[%s],\"secondFacteurExige\":false,"
                + "\"plages\":[{\"jours\":[\"MONDAY\",\"TUESDAY\",\"WEDNESDAY\",\"THURSDAY\",\"FRIDAY\",\"SATURDAY\","
                + "\"SUNDAY\"],\"debut\":\"00:00\",\"fin\":\"23:59\"}],\"approbationDesServicesDeclares\":true,"
                + "\"motif\":\"Règles ouvertes d'essai\"}").formatted(ids, ids);
    }
}
