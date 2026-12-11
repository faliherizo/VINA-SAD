package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.DepotConsignesDeSecurite;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des consignes de sécurité (critère 3.5, Liquibase 073). Une consigne s'insère, puis
 * se retire une fois : la mise à jour ne touche que les colonnes du retrait, sous condition qu'il n'ait
 * pas eu lieu — et la base, sur PostgreSQL, refuse toute autre réécriture.
 */
@Repository
public class DepotConsignesDeSecuriteJdbc implements DepotConsignesDeSecurite {

    private static final String COLONNES = "select identifiant, usager_id, categorie_valeur_id, texte, debut, fin, "
            + "auteur, consignee_a, retiree_par, retiree_a, motif_retrait from consigne_securite ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotConsignesDeSecuriteJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void ajouter(ConsigneDeSecurite consigne) {
        jdbc.update("insert into consigne_securite (identifiant, usager_id, etablissement, categorie_valeur_id, texte, "
                + "debut, fin, auteur, consignee_a) values (:identifiant, :usager, :etablissement, :categorie, :texte, "
                + ":debut, :fin, :auteur, :consigneeA)", new MapSqlParameterSource("identifiant", consigne.identifiant())
                .addValue("usager", consigne.usager().valeur())
                .addValue("etablissement", consigne.etablissement().code())
                .addValue("categorie", consigne.categorie().valeur()).addValue("texte", consigne.texte())
                .addValue("debut", consigne.debut()).addValue("fin", consigne.fin().orElse(null), Types.DATE)
                .addValue("auteur", consigne.auteur())
                .addValue("consigneeA", LocalDateTime.ofInstant(consigne.consigneeA(), ZoneOffset.UTC)));
    }

    @Override
    @Transactional
    public void retirer(ConsigneDeSecurite retiree) {
        ConsigneDeSecurite.Retrait retrait = retiree.retrait()
                .orElseThrow(() -> new IllegalArgumentException("Seule une consigne retirée s'inscrit comme telle."));
        int modifiees = jdbc.update("update consigne_securite set retiree_par = :par, retiree_a = :le, motif_retrait = "
                + ":motif where identifiant = :identifiant and etablissement = :etablissement and retiree_a is null",
                new MapSqlParameterSource("identifiant", retiree.identifiant())
                        .addValue("etablissement", retiree.etablissement().code()).addValue("par", retrait.par())
                        .addValue("le", LocalDateTime.ofInstant(retrait.le(), ZoneOffset.UTC))
                        .addValue("motif", retrait.motif()));
        if (modifiees == 0) {
            throw new RegleMetierViolee("refus.infrastructure.persistance.consigne-deja-retiree",
                    "Cette consigne est déjà retirée.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ConsigneDeSecurite> parIdentifiant(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                       UUID consigne) {
        return jdbc.query(COLONNES + "where etablissement = :etablissement and usager_id = :usager "
                + "and identifiant = :identifiant", parametres(contexte, usager).addValue("identifiant", consigne),
                lecture(contexte.etablissement())).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConsigneDeSecurite> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return jdbc.query(COLONNES + "where etablissement = :etablissement and usager_id = :usager "
                + "order by consignee_a desc, identifiant", parametres(contexte, usager), lecture(contexte.etablissement()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConsigneDeSecurite> enVigueurPour(ContexteAutorisation contexte, Collection<IdentifiantUsager> usagers,
                                                  LocalDate jour) {
        if (usagers.isEmpty()) {
            return List.of();
        }
        return jdbc.query(COLONNES + "where etablissement = :etablissement and usager_id in (:usagers) "
                + "and retiree_a is null and debut <= :jour and (fin is null or fin >= :jour) "
                + "order by usager_id, debut desc, identifiant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("usagers", usagers.stream().map(IdentifiantUsager::valeur).toList())
                        .addValue("jour", jour), lecture(contexte.etablissement()));
    }

    private static MapSqlParameterSource parametres(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("usager", usager.valeur());
    }

    private RowMapper<ConsigneDeSecurite> lecture(IdentifiantEtablissement etablissement) {
        return (ligne, rang) -> new ConsigneDeSecurite(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")), etablissement,
                new IdentifiantValeur(dialecte.lireUuid(ligne, "categorie_valeur_id")), ligne.getString("texte"),
                ligne.getObject("debut", LocalDate.class), Optional.ofNullable(ligne.getObject("fin", LocalDate.class)),
                ligne.getString("auteur"), ligne.getObject("consignee_a", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                retrait(ligne));
    }

    private static Optional<ConsigneDeSecurite.Retrait> retrait(ResultSet ligne) throws SQLException {
        LocalDateTime le = ligne.getObject("retiree_a", LocalDateTime.class);
        return le == null ? Optional.empty() : Optional.of(new ConsigneDeSecurite.Retrait(
                ligne.getString("retiree_par"), le.toInstant(ZoneOffset.UTC), ligne.getString("motif_retrait")));
    }
}
