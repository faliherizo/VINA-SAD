package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.billetterie.NumeroDeReference;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Compteur des numéros de référence des demandes de soutien (ADR-0105), dans la couche SQL par SGBD (ADR-0229,
 * ADR-0258) : un rang par année, commun à la plateforme.
 *
 * <p>L'incrément atomique est le contrat : deux ouvertures simultanées n'obtiennent jamais le même rang, et les rangs
 * d'une année se suivent sans trou. Une seule instruction, sur le patron de {@link CompteurParFenetreJdbc} : un
 * {@link Upsert} que le dialecte rédige — {@code insert … on conflict (annee) do update … returning} sur PostgreSQL,
 * {@code merge … with (updlock, holdlock) … output inserted.dernier} sur SQL Server. La ligne de l'année est créée à
 * la première ouverture et incrémentée, sous son verrou de ligne, aux suivantes. JPA n'offre ni l'un ni l'autre : un
 * verrou pessimiste suivi d'un {@code save} demanderait deux allers-retours et une ligne déjà présente pour la
 * première ouverture de l'année.
 */
@Component
public class CompteurDeBilletsJdbc {

    private static final Upsert RESERVER = Upsert.dans("compteur_de_billets").colonne("annee", "?")
            .colonne("dernier", "1").surLaCle("annee").incrementer("dernier").renvoyer("dernier");

    private final JdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public CompteurDeBilletsJdbc(JdbcTemplate jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    /** Le prochain numéro de l'année, réservé : il ne sera rendu à personne d'autre. */
    public NumeroDeReference reserver(int annee) {
        return NumeroDeReference.de(annee, jdbc.queryForObject(dialecte.upsert(RESERVER), Integer.class, annee));
    }
}
