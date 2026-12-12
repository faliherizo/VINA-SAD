package ca.vinaitsolution.telesoin;

import java.util.List;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Les règles par type qu'un essai publie pour ouvrir le portail d'un type (ADR-0141) : toutes les fonctions, tous les
 * renseignements, les catégories de pièces actives de l'établissement, toute heure, sans limite, le second facteur
 * de la plateforme, services déclarés soumis à approbation. Un type non réglé a les règles fermées : sans cette
 * publication, le portail refuse.
 *
 * <p>Tout compte de partenaire exige un second facteur actif (US-624, ADR-0234) : un essai qui rattache un compte au
 * portail lui en donne un par {@link #secondFacteurActif}, comme la connexion l'aurait imposé.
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
                + "\"ECHEANCE\"],\"piecesVisibles\":[%s],\"piecesDeposables\":[%s],\"secondFacteur\":\"APPLICATION_D_AUTHENTIFICATION\","
                + "\"plages\":[{\"jours\":[\"MONDAY\",\"TUESDAY\",\"WEDNESDAY\",\"THURSDAY\",\"FRIDAY\",\"SATURDAY\","
                + "\"SUNDAY\"],\"debut\":\"00:00\",\"fin\":\"23:59\"}],\"approbationDesServicesDeclares\":true,"
                + "\"motif\":\"Règles ouvertes d'essai\"}").formatted(ids, ids);
    }

    /**
     * Donne à ce compte un second facteur actif, s'il n'en a pas : ce que l'enrôlement guidé de la première connexion
     * aurait fait. Le secret est un secret d'essai public, jamais celui d'un compte réel.
     */
    public static void secondFacteurActif(JdbcTemplate jdbc, String compte) {
        jdbc.update("insert into second_facteur (compte, secret, etat, echecs_consecutifs) select ?, "
                + "'JBSWY3DPEHPK3PXP', 'ACTIF', 0 where not exists (select 1 from second_facteur where compte = ?)",
                compte, compte);
    }
}
