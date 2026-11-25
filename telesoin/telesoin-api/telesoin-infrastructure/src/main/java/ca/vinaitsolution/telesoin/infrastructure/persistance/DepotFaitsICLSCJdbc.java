package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.DepotFaitsICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSCPropose;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitRecuDICLSC;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Faits reçus d'I-CLSC et décisions de l'équipe (critère 19.8, ADR-0112, Liquibase 151), en ajout seul. */
@Repository
public class DepotFaitsICLSCJdbc implements DepotFaitsICLSC {

    private static final String LECTURE = "select f.identifiant, f.etablissement, f.usager_id, f.cle, f.nature, "
            + "f.identifiant_iclsc, f.objet, f.survenu, f.code_de_service, f.detail, f.lot_id, f.recu_le, d.issue, "
            + "d.motif, d.par, d.le from fait_recu_d_iclsc f "
            + "left join decision_sur_fait_iclsc d on d.fait_id = f.identifiant where f.etablissement = :etablissement ";

    private final NamedParameterJdbcTemplate jdbc;

    public DepotFaitsICLSCJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public boolean proposer(FaitICLSCPropose propose) {
        FaitRecuDICLSC fait = propose.fait();
        return jdbc.update("insert into fait_recu_d_iclsc (identifiant, etablissement, usager_id, cle, nature, "
                        + "identifiant_iclsc, objet, survenu, code_de_service, detail, lot_id, recu_le) values "
                        + "(:fait, :etablissement, :usager, :cle, :nature, :iclsc, :objet, :survenu, :service, :detail, "
                        + ":lot, :recu) on conflict (etablissement, cle) do nothing",
                communs(propose).addValue("cle", fait.cle()).addValue("nature", fait.nature().name())
                        .addValue("iclsc", fait.identifiantICLSC()).addValue("objet", fait.objet())
                        .addValue("survenu", utc(fait.survenu())).addValue("service", fait.codeDeService())
                        .addValue("detail", fait.detail()).addValue("lot", propose.lot())
                        .addValue("recu", utc(propose.recuLe()))) == 1;
    }

    @Override
    @Transactional
    public void decider(FaitICLSCPropose decide) {
        FaitICLSCPropose.Decision decision = decide.decision().orElseThrow();
        jdbc.update("insert into decision_sur_fait_iclsc (fait_id, etablissement, usager_id, issue, motif, par, le) "
                        + "values (:fait, :etablissement, :usager, :issue, :motif, :par, :le)",
                communs(decide).addValue("issue", decision.issue().name()).addValue("motif", decision.motif())
                        .addValue("par", decision.par()).addValue("le", utc(decision.le())));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FaitICLSCPropose> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query(LECTURE + "and f.identifiant = :fait", new MapSqlParameterSource("fait", identifiant)
                .addValue("etablissement", contexte.etablissement().code()), DepotFaitsICLSCJdbc::lire).stream()
                .findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FaitICLSCPropose> recents(ContexteAutorisation contexte, boolean aDeciderSeulement, int limite) {
        String filtre = aDeciderSeulement ? "and d.fait_id is null order by f.recu_le, f.survenu, f.identifiant "
                : "order by d.fait_id is not null, f.recu_le desc, f.survenu desc, f.identifiant ";
        return jdbc.query(LECTURE + filtre + "limit :limite", new MapSqlParameterSource("limite", limite)
                .addValue("etablissement", contexte.etablissement().code()), DepotFaitsICLSCJdbc::lire);
    }

    private static MapSqlParameterSource communs(FaitICLSCPropose fait) {
        return new MapSqlParameterSource("fait", fait.identifiant())
                .addValue("etablissement", fait.etablissement().code()).addValue("usager", fait.usager().valeur());
    }

    private static FaitICLSCPropose lire(ResultSet ligne, int rang) throws SQLException {
        String issue = ligne.getString("issue");
        Optional<FaitICLSCPropose.Decision> decision = issue == null ? Optional.empty()
                : Optional.of(new FaitICLSCPropose.Decision(FaitICLSCPropose.Issue.valueOf(issue),
                        ligne.getString("motif"), ligne.getString("par"), instant(ligne, "le")));
        return new FaitICLSCPropose(ligne.getObject("identifiant", UUID.class),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                new IdentifiantUsager(ligne.getObject("usager_id", UUID.class)),
                new FaitRecuDICLSC(ligne.getString("cle"), FaitRecuDICLSC.Nature.valueOf(ligne.getString("nature")),
                        ligne.getString("identifiant_iclsc"), ligne.getString("objet"), instant(ligne, "survenu"),
                        ligne.getString("code_de_service"), ligne.getString("detail")),
                ligne.getObject("lot_id", UUID.class), instant(ligne, "recu_le"), decision);
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
