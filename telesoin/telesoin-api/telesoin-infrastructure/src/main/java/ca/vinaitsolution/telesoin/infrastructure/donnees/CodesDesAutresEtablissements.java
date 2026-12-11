package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * Les codes de protocole et de questionnaire que possèdent d'autres établissements (critère 13.9, ADR-0090, ADR-0229) :
 * l'export n'emporte pas, et la destruction n'efface pas, les règles d'un code qu'un autre établissement partage.
 *
 * <p>Sous le cloisonnement, une sous-requête ne verrait pas les autres établissements, et la garde serait vide. Les
 * codes sont donc lus avant, sous le contournement {@link MotifDeContournement#VERIFICATION_D_UNICITE} — qui l'emporte
 * sur l'identité de l'administrateur —, et liés à la sélection comme une liste. Même lecture sur chaque SGBD; les
 * fonctions {@code telesoin_*_d_autres_etablissements} de PostgreSQL (133), du propriétaire hors RLS, n'ont pas
 * d'équivalent sur SQL Server, dont la Security Policy vise aussi le propriétaire. Seuls des codes sortent, jamais une
 * ligne.
 */
public final class CodesDesAutresEtablissements {

    private static final String PROTOCOLES = "select code from protocole_version where etablissement <> :etablissement "
            + "union select code from protocole_brouillon where etablissement <> :etablissement";
    private static final String QUESTIONNAIRES =
            "select code from questionnaire_brouillon where etablissement <> :etablissement";

    /* Une liste SQL n'est jamais vide; aucun protocole ni questionnaire ne porte un code vide. */
    private static final List<String> AUCUN = List.of("");

    private CodesDesAutresEtablissements() {
    }

    public static List<String> protocoles(NamedParameterJdbcTemplate jdbc, CloisonnementDeLaBase cloisonnement,
                                   IdentifiantEtablissement etablissement) {
        return lire(PROTOCOLES, jdbc, cloisonnement, etablissement);
    }

    public static List<String> questionnaires(NamedParameterJdbcTemplate jdbc, CloisonnementDeLaBase cloisonnement,
                                       IdentifiantEtablissement etablissement) {
        return lire(QUESTIONNAIRES, jdbc, cloisonnement, etablissement);
    }

    private static List<String> lire(String requete, NamedParameterJdbcTemplate jdbc,
                                     CloisonnementDeLaBase cloisonnement, IdentifiantEtablissement etablissement) {
        List<String> codes = cloisonnement.contourner(MotifDeContournement.VERIFICATION_D_UNICITE, () ->
                jdbc.queryForList(requete, Map.of("etablissement", etablissement.code()), String.class));
        return codes.isEmpty() ? AUCUN : codes;
    }
}
