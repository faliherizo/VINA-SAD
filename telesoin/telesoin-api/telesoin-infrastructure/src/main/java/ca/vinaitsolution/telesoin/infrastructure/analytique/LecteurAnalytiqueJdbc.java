package ca.vinaitsolution.telesoin.infrastructure.analytique;

import ca.vinaitsolution.telesoin.domain.analytique.CatalogueAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.ColonneAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.LecteurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.NatureDeColonne;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RequeteAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.ResultatAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.VueAnalytique;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lecture des vues analytiques pour une personne connectée (critère 11.3, ADR-0098).
 *
 * <p>Le catalogue est le dictionnaire de données des vues, lu dans la base par le dialecte du SGBD servi : vues du
 * schéma {@code analytique}, colonnes, types et commentaires ({@code MS_Description} sur SQL Server). Une vue ou une colonne sans commentaire n'y entre pas — non documentée, elle ne se
 * lit pas —, et l'essai d'architecture sur PostgreSQL exige qu'il n'y en ait aucune.
 *
 * <p>La lecture passe par la connexion de l'application, sous le rôle {@code telesoin_application} et
 * l'établissement de l'appelant (ADR-0090) : les vues filtrent elles-mêmes sur cet établissement.
 */
@Component
public class LecteurAnalytiqueJdbc implements LecteurAnalytique {

    private static final String SCHEMA = "analytique";

    /* Noms des types dans la langue de PostgreSQL puis dans celle de SQL Server (US-609-f). */
    private static final Set<String> NOMBRES = Set.of("smallint", "integer", "bigint", "numeric", "real",
            "double precision", "tinyint", "int", "decimal", "float", "money", "smallmoney");
    private static final Set<String> INSTANTS = Set.of("timestamp without time zone", "timestamp with time zone",
            "datetime2", "datetimeoffset", "datetime", "smalldatetime");
    private static final Set<String> BOOLEENS = Set.of("boolean", "bit");

    private final JdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public LecteurAnalytiqueJdbc(JdbcTemplate jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    @Override
    @Transactional(readOnly = true)
    public CatalogueAnalytique catalogue() {
        if (!Boolean.TRUE.equals(jdbc.execute((ConnectionCallback<Boolean>) connexion ->
                dialecte.sgbd().nomDuProduit().equals(connexion.getMetaData().getDatabaseProductName())))) {
            // La base en mémoire du développement n'a pas de schéma analytique (Liquibase 120 et 292 : PostgreSQL et
            // SQL Server seulement).
            return new CatalogueAnalytique(List.of());
        }
        Map<String, String> descriptions = new LinkedHashMap<>();
        Map<String, List<ColonneAnalytique>> colonnes = new LinkedHashMap<>();
        jdbc.query(dialecte.vuesDuSchema(), ligne -> {
            String vue = ligne.getString("objet");
            descriptions.putIfAbsent(vue, ligne.getString("description_objet"));
            String description = ligne.getString("description_colonne");
            if (description.isBlank()) {
                return;
            }
            colonnes.computeIfAbsent(vue, cle -> new ArrayList<>()).add(new ColonneAnalytique(
                    ligne.getString("colonne"), nature(ligne.getString("type")), description));
        }, SCHEMA);
        List<VueAnalytique> vues = new ArrayList<>();
        colonnes.forEach((vue, siennes) -> {
            if (!descriptions.get(vue).isBlank()) {
                vues.add(new VueAnalytique(vue, descriptions.get(vue), siennes));
            }
        });
        return new CatalogueAnalytique(vues);
    }

    @Override
    @Transactional(readOnly = true)
    public ResultatAnalytique lire(IdentifiantEtablissement etablissement, RequeteAnalytique requete,
                                   PageDeLecture page) {
        return jdbc.execute((ConnectionCallback<ResultatAnalytique>) connexion ->
                LignesAnalytiques.lire(connexion, requete, page, dialecte));
    }

    static NatureDeColonne nature(String type) {
        if (NOMBRES.contains(type)) {
            return NatureDeColonne.NOMBRE;
        }
        if (INSTANTS.contains(type)) {
            return NatureDeColonne.INSTANT;
        }
        if (BOOLEENS.contains(type)) {
            return NatureDeColonne.BOOLEEN;
        }
        return "date".equals(type) ? NatureDeColonne.DATE : NatureDeColonne.TEXTE;
    }
}
