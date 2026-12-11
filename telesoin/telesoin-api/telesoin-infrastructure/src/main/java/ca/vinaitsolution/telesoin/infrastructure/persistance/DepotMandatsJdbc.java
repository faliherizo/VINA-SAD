package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partenaire.CoteDeLEchange;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotMandats;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.MessageDeMandat;
import ca.vinaitsolution.telesoin.domain.partenaire.Signalement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des mandats confiés aux partenaires, de leurs messages et de leurs signalements (critères 8.2
 * à 8.5, Liquibase 092, ADR-0047). Un mandat reçoit sa fin, un signalement sa prise en charge, une fois, sous
 * condition; les messages s'ajoutent. Sur PostgreSQL, la base refuse toute autre réécriture.
 */
@Repository
public class DepotMandatsJdbc implements DepotMandats {

    private static final String MANDATS = "select identifiant, partenaire_id, entente_id, orientation_id, demande_id, "
            + "usager_id, equipe_id, service_valeur_id, accepte_par, confie_le, termine_par, termine_le, motif_fin "
            + "from mandat_partenaire where etablissement = :etablissement ";
    private static final String SIGNALEMENTS = "select identifiant, mandat_id, nature_valeur_id, description, "
            + "signale_par, signale_le, pris_en_charge_par, pris_en_charge_le, suite from mandat_signalement "
            + "where etablissement = :etablissement ";
    private static final String RECENTS = "order by confie_le desc, identifiant";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotMandatsJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void confier(Mandat mandat) {
        jdbc.update("insert into mandat_partenaire (identifiant, etablissement, partenaire_id, entente_id, "
                + "orientation_id, demande_id, usager_id, equipe_id, service_valeur_id, accepte_par, confie_le) values "
                + "(:id, :etablissement, :partenaire, :entente, :orientation, :demande, :usager, :equipe, :service, "
                + ":par, :le)", new MapSqlParameterSource("id", mandat.identifiant())
                .addValue("etablissement", mandat.etablissement().code()).addValue("partenaire", mandat.partenaire())
                .addValue("entente", mandat.entente()).addValue("orientation", mandat.orientation())
                .addValue("demande", mandat.demande()).addValue("usager", mandat.usager().valeur())
                .addValue("equipe", mandat.equipe().valeur()).addValue("service", mandat.service().valeur())
                .addValue("par", mandat.acceptePar()).addValue("le", InstantsEnBase.versBase(mandat.confieLe())));
    }

    @Override
    @Transactional
    public boolean terminer(Mandat termine) {
        Mandat.Fin fin = termine.fin().orElseThrow();
        return jdbc.update("update mandat_partenaire set termine_par = :par, termine_le = :le, motif_fin = :motif "
                + "where identifiant = :id and etablissement = :etablissement and termine_par is null",
                new MapSqlParameterSource("id", termine.identifiant())
                        .addValue("etablissement", termine.etablissement().code()).addValue("par", fin.par())
                        .addValue("le", InstantsEnBase.versBase(fin.le())).addValue("motif", fin.motif())) == 1;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Mandat> mandat(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query(MANDATS + "and identifiant = :id", parametres(contexte).addValue("id", identifiant),
                (ligne, rang) -> mandat(contexte, ligne)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Mandat> duPartenaire(ContexteAutorisation contexte, UUID partenaire) {
        return jdbc.query(MANDATS + "and partenaire_id = :partenaire " + RECENTS,
                parametres(contexte).addValue("partenaire", partenaire), (ligne, rang) -> mandat(contexte, ligne));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Mandat> desEquipes(ContexteAutorisation contexte, PorteeDeLecture portee) {
        return jdbc.query(MANDATS + "and (:tous = :oui or equipe_id in (:equipes)) " + RECENTS,
                parametres(contexte).addValue("tous", !portee.limiteeAuxEquipes()).addValue("oui", true)
                        .addValue("equipes", ClauseInJamaisVide.ouAucune(portee.equipes().stream()
                                .map(IdentifiantEquipe::valeur).toList())),
                (ligne, rang) -> mandat(contexte, ligne));
    }

    @Override
    @Transactional
    public void ecrire(MessageDeMandat message) {
        jdbc.update("insert into mandat_message (identifiant, mandat_id, etablissement, usager_id, auteur, cote, "
                + "ecrit_le, texte) select :id, m.identifiant, m.etablissement, m.usager_id, :auteur, :cote, :le, :texte "
                + "from mandat_partenaire m where m.identifiant = :mandat", new MapSqlParameterSource("id",
                message.identifiant()).addValue("mandat", message.mandat()).addValue("auteur", message.auteur())
                .addValue("cote", message.cote().name()).addValue("le", InstantsEnBase.versBase(message.ecritLe()))
                .addValue("texte", message.texte()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<MessageDeMandat> messages(ContexteAutorisation contexte, Collection<UUID> mandats) {
        return jdbc.query("select identifiant, mandat_id, auteur, cote, ecrit_le, texte from mandat_message where "
                + "etablissement = :etablissement and mandat_id in (:mandats) order by ecrit_le, identifiant",
                parametres(contexte).addValue("mandats", ClauseInJamaisVide.ouAucune(mandats)),
                (ligne, rang) -> new MessageDeMandat(dialecte.lireUuid(ligne, "identifiant"),
                        dialecte.lireUuid(ligne, "mandat_id"), ligne.getString("auteur"),
                        CoteDeLEchange.valueOf(ligne.getString("cote")), InstantsEnBase.lire(ligne, "ecrit_le"),
                        ligne.getString("texte")));
    }

    @Override
    @Transactional
    public void signaler(Signalement signalement) {
        jdbc.update("insert into mandat_signalement (identifiant, mandat_id, etablissement, usager_id, nature_valeur_id, "
                + "description, signale_par, signale_le) select :id, m.identifiant, m.etablissement, m.usager_id, "
                + ":nature, :description, :par, :le from mandat_partenaire m where m.identifiant = :mandat",
                new MapSqlParameterSource("id", signalement.identifiant()).addValue("mandat", signalement.mandat())
                        .addValue("nature", signalement.nature().valeur())
                        .addValue("description", signalement.description()).addValue("par", signalement.signalePar())
                        .addValue("le", InstantsEnBase.versBase(signalement.signaleLe())));
    }

    @Override
    @Transactional
    public boolean prendreEnCharge(Signalement pris) {
        Signalement.PriseEnCharge prise = pris.priseEnCharge().orElseThrow();
        return jdbc.update("update mandat_signalement set pris_en_charge_par = :par, pris_en_charge_le = :le, "
                + "suite = :suite where identifiant = :id and pris_en_charge_par is null",
                new MapSqlParameterSource("id", pris.identifiant()).addValue("par", prise.par())
                        .addValue("le", InstantsEnBase.versBase(prise.le())).addValue("suite", prise.suite())) == 1;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Signalement> signalement(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query(SIGNALEMENTS + "and identifiant = :id", parametres(contexte).addValue("id", identifiant),
                (ligne, rang) -> signalement(ligne)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Signalement> signalements(ContexteAutorisation contexte, Collection<UUID> mandats) {
        return jdbc.query(SIGNALEMENTS + "and mandat_id in (:mandats) order by signale_le desc, identifiant",
                parametres(contexte).addValue("mandats", ClauseInJamaisVide.ouAucune(mandats)),
                (ligne, rang) -> signalement(ligne));
    }

    private Mandat mandat(ContexteAutorisation contexte, ResultSet ligne) throws SQLException {
        String terminePar = ligne.getString("termine_par");
        return new Mandat(dialecte.lireUuid(ligne, "identifiant"), contexte.etablissement(),
                dialecte.lireUuid(ligne, "partenaire_id"), dialecte.lireUuid(ligne, "entente_id"),
                dialecte.lireUuid(ligne, "orientation_id"), dialecte.lireUuid(ligne, "demande_id"),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                new IdentifiantEquipe(dialecte.lireUuid(ligne, "equipe_id")),
                new IdentifiantValeur(dialecte.lireUuid(ligne, "service_valeur_id")), ligne.getString("accepte_par"),
                InstantsEnBase.lire(ligne, "confie_le"), terminePar == null ? Optional.empty()
                : Optional.of(new Mandat.Fin(terminePar, InstantsEnBase.lire(ligne, "termine_le"),
                        ligne.getString("motif_fin"))));
    }

    private Signalement signalement(ResultSet ligne) throws SQLException {
        String prisPar = ligne.getString("pris_en_charge_par");
        return new Signalement(dialecte.lireUuid(ligne, "identifiant"), dialecte.lireUuid(ligne, "mandat_id"),
                new IdentifiantValeur(dialecte.lireUuid(ligne, "nature_valeur_id")), ligne.getString("description"),
                ligne.getString("signale_par"), InstantsEnBase.lire(ligne, "signale_le"), prisPar == null
                ? Optional.empty() : Optional.of(new Signalement.PriseEnCharge(prisPar,
                        InstantsEnBase.lire(ligne, "pris_en_charge_le"), ligne.getString("suite"))));
    }

    private static MapSqlParameterSource parametres(ContexteAutorisation contexte) {
        return new MapSqlParameterSource("etablissement", contexte.etablissement().code());
    }
}
