package ca.vinaitsolution.telesoin.infrastructure.soutien;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.soutien.AccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.DecisionSurLAcces;
import ca.vinaitsolution.telesoin.domain.soutien.DemandeDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.DepotAccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.NatureDeLaDecision;
import ca.vinaitsolution.telesoin.domain.soutien.PorteeDuSoutien;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Accès de soutien, portées et décisions (Liquibase 083; ADR-0037), en ajout seul : une décision est une
 * ligne de plus, au rang que lui donne la suite des décisions; la clé (accès, rang) refuse qu'une seconde
 * personne décide la même chose entre-temps.
 */
@Repository
public class DepotAccesDeSoutienJdbc implements DepotAccesDeSoutien {

    private static final String DEMANDES = "select identifiant, etablissement, demandeur, motif, reference_du_billet, "
            + "heures_demandees, demande_le from acces_de_soutien ";

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotAccesDeSoutienJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void demander(AccesDeSoutien acces) {
        DemandeDeSoutien demande = acces.demande();
        jdbc.sql("insert into acces_de_soutien (identifiant, etablissement, demandeur, motif, reference_du_billet, "
                        + "heures_demandees, demande_le) values (?, ?, ?, ?, ?, ?, ?)")
                .params(acces.identifiant(), acces.etablissement().code(), acces.demandeur(), demande.motif(),
                        demande.referenceDuBillet(), demande.heures(), versBase(acces.demandeLe()))
                .update();
        for (PorteeDuSoutien portee : demande.portees()) {
            jdbc.sql("insert into acces_de_soutien_portee (acces, etablissement, portee) values (?, ?, ?)")
                    .params(acces.identifiant(), acces.etablissement().code(), portee.name()).update();
        }
    }

    @Override
    @Transactional
    public void decider(AccesDeSoutien decide) {
        DecisionSurLAcces decision = decide.derniereDecision()
                .orElseThrow(() -> new RegleMetierViolee("refus.infrastructure.soutien.acces-aucune-decision-consigner",
                        "Cet accès n'a aucune décision à consigner."));
        try {
            jdbc.sql("insert into decision_sur_acces_de_soutien (acces, rang, etablissement, nature, par, motif, "
                            + "decidee_le, fin_accordee) values (?, ?, ?, ?, ?, ?, ?, ?)")
                    .params(decide.identifiant(), decide.decisions().size(), decide.etablissement().code(),
                            decision.nature().name(), decision.par(), decision.motif(), versBase(decision.le()),
                            decision.finAccordee().map(DepotAccesDeSoutienJdbc::versBase).orElse(null))
                    .update();
        } catch (DuplicateKeyException concurrente) {
            throw new RegleMetierViolee("refus.infrastructure.soutien.acces-soutien-vient-etre-decide-autre-personne",
                    "Cet accès de soutien vient d'être décidé par une autre personne.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AccesDeSoutien> acces(UUID identifiant) {
        return lire("where identifiant = ?", identifiant).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccesDeSoutien> de(IdentifiantEtablissement etablissement) {
        return lire("where etablissement = ? order by demande_le desc, identifiant", etablissement.code());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccesDeSoutien> tous() {
        return lire("order by demande_le desc, identifiant");
    }

    private record Ligne(UUID identifiant, IdentifiantEtablissement etablissement, String demandeur, String motif,
                         String billet, int heures, Instant demandeLe) {
    }

    private List<AccesDeSoutien> lire(String filtre, Object... parametres) {
        List<Ligne> lignes = jdbc.sql(DEMANDES + filtre).params(parametres)
                .query((ligne, rang) -> new Ligne(dialecte.lireUuid(ligne, "identifiant"),
                        new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("demandeur"),
                        ligne.getString("motif"), ligne.getString("reference_du_billet"),
                        ligne.getInt("heures_demandees"), depuisBase(ligne, "demande_le")))
                .list();
        return lignes.stream().map(lue -> new AccesDeSoutien(lue.identifiant(), lue.etablissement(), lue.demandeur(),
                new DemandeDeSoutien(lue.motif(), lue.billet(), portees(lue.identifiant()), lue.heures()),
                lue.demandeLe(), decisions(lue.identifiant()))).toList();
    }

    private Set<PorteeDuSoutien> portees(UUID acces) {
        Set<PorteeDuSoutien> portees = EnumSet.noneOf(PorteeDuSoutien.class);
        jdbc.sql("select portee from acces_de_soutien_portee where acces = ?").param(acces)
                .query(String.class).list().forEach(portee -> portees.add(PorteeDuSoutien.valueOf(portee)));
        return portees;
    }

    private List<DecisionSurLAcces> decisions(UUID acces) {
        return jdbc.sql("select nature, par, motif, decidee_le, fin_accordee from decision_sur_acces_de_soutien "
                        + "where acces = ? order by rang").param(acces)
                .query(DepotAccesDeSoutienJdbc::decision).list();
    }

    private static DecisionSurLAcces decision(ResultSet ligne, int rang) throws SQLException {
        return new DecisionSurLAcces(NatureDeLaDecision.valueOf(ligne.getString("nature")), ligne.getString("par"),
                ligne.getString("motif"), depuisBase(ligne, "decidee_le"),
                Optional.ofNullable(depuisBase(ligne, "fin_accordee")));
    }

    static LocalDateTime versBase(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    static Instant depuisBase(ResultSet ligne, String colonne) throws SQLException {
        LocalDateTime lu = ligne.getObject(colonne, LocalDateTime.class);
        return lu == null ? null : lu.toInstant(ZoneOffset.UTC);
    }
}
