package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Les doublons d'usagers et leurs décisions (critère 19.7, ADR-0065, Liquibase 109), en ajout seul. */
@Repository
public class DepotDoublonsDUsagersJdbc implements DepotDoublonsDUsagers {

    private static final String DOUBLONS = "select identifiant, etablissement, conserve_id, verse_id, origine, "
            + "message_id, signale_le from doublon_d_usagers d where etablissement = :etablissement ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;
    private final String etat;

    public DepotDoublonsDUsagersJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
        this.etat = "coalesce((select x.etat from decision_sur_doublon x where x.doublon_id = "
                + "d.identifiant order by x.rang desc " + dialecte.limiter("1") + "), 'PROPOSE')";
    }

    @Override
    @Transactional
    public void signaler(DoublonDUsagers doublon) {
        jdbc.update("insert into doublon_d_usagers (identifiant, etablissement, conserve_id, verse_id, origine, "
                        + "message_id, signale_le) values (:doublon, :etablissement, :conserve, :verse, :origine, "
                        + ":message, :signale)", communs(doublon).addValue("origine", doublon.origine().name())
                        .addValue("message", doublon.message().orElse(null)).addValue("signale", utc(doublon.signaleLe())));
    }

    @Override
    @Transactional
    public void decider(DoublonDUsagers doublon) {
        DoublonDUsagers.Decision decision = doublon.decisions().getLast();
        jdbc.update("insert into decision_sur_doublon (doublon_id, rang, etablissement, conserve_id, verse_id, etat, "
                        + "motif, par, le) values (:doublon, :rang, :etablissement, :conserve, :verse, :etat, :motif, "
                        + ":par, :le)", communs(doublon).addValue("rang", doublon.decisions().size())
                        .addValue("etat", decision.etat().name()).addValue("motif", decision.motif())
                        .addValue("par", decision.par()).addValue("le", utc(decision.le())));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DoublonDUsagers> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return lire(contexte, "and identifiant = :doublon", new MapSqlParameterSource("doublon", identifiant))
                .stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DoublonDUsagers> entre(ContexteAutorisation contexte, IdentifiantUsager un, IdentifiantUsager autre) {
        return lire(contexte, "and ((conserve_id = :un and verse_id = :autre) or (conserve_id = :autre and verse_id = "
                + ":un)) order by signale_le", new MapSqlParameterSource("un", un.valeur())
                .addValue("autre", autre.valeur()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DoublonDUsagers> quiNomment(ContexteAutorisation contexte, IdentifiantUsager dossier) {
        return lire(contexte, "and (conserve_id = :dossier or verse_id = :dossier) order by signale_le, identifiant",
                new MapSqlParameterSource("dossier", dossier.valeur()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DoublonDUsagers> recents(ContexteAutorisation contexte, boolean aDeciderSeulement, int limite) {
        String filtre = aDeciderSeulement ? "and " + etat + " = 'PROPOSE' order by signale_le, identifiant "
                : "order by signale_le desc, identifiant ";
        return lire(contexte, filtre + dialecte.limiter(":limite"), new MapSqlParameterSource("limite", limite));
    }

    private List<DoublonDUsagers> lire(ContexteAutorisation contexte, String filtre, MapSqlParameterSource parametres) {
        parametres.addValue("etablissement", contexte.etablissement().code());
        List<DoublonDUsagers> lus = jdbc.query(DOUBLONS + filtre, parametres, (ligne, rang) -> new DoublonDUsagers(
                dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "conserve_id")),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "verse_id")),
                DoublonDUsagers.Origine.valueOf(ligne.getString("origine")),
                Optional.ofNullable(dialecte.lireUuid(ligne, "message_id")),
                ligne.getObject("signale_le", LocalDateTime.class).toInstant(ZoneOffset.UTC), List.of()));
        if (lus.isEmpty()) {
            return lus;
        }
        Map<UUID, List<DoublonDUsagers.Decision>> decisions = jdbc.query("select doublon_id, etat, motif, par, le "
                        + "from decision_sur_doublon where doublon_id in (:doublons) order by doublon_id, rang",
                new MapSqlParameterSource("doublons", lus.stream().map(DoublonDUsagers::identifiant).toList()),
                (ligne, rang) -> Map.entry(dialecte.lireUuid(ligne, "doublon_id"), new DoublonDUsagers.Decision(
                        DoublonDUsagers.Etat.valueOf(ligne.getString("etat")), ligne.getString("motif"),
                        ligne.getString("par"), ligne.getObject("le", LocalDateTime.class).toInstant(ZoneOffset.UTC))))
                .stream().collect(Collectors.groupingBy(Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        return lus.stream().map(doublon -> new DoublonDUsagers(doublon.identifiant(), doublon.etablissement(),
                doublon.conserve(), doublon.verse(), doublon.origine(), doublon.message(), doublon.signaleLe(),
                decisions.getOrDefault(doublon.identifiant(), List.of()))).toList();
    }

    private static MapSqlParameterSource communs(DoublonDUsagers doublon) {
        return new MapSqlParameterSource("doublon", doublon.identifiant())
                .addValue("etablissement", doublon.etablissement().code())
                .addValue("conserve", doublon.conserve().valeur()).addValue("verse", doublon.verse().valeur());
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
