package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.AccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.ConsultationDuPlanPartage;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPlansPartages;
import ca.vinaitsolution.telesoin.domain.partenaire.InscriptionAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PartenaireAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PlanVise;
import ca.vinaitsolution.telesoin.domain.partenaire.PorteeDeLaLecture;
import ca.vinaitsolution.telesoin.domain.partenaire.RetraitAuPlan;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Partenaires nommés aux plans, accès en lecture seule et lectures depuis le portail (addenda 1, Q18; ADR-0178,
 * Liquibase 222), en ajout seul : un retrait s'inscrit une fois dans sa table, à clé primaire, et rien ne se réécrit.
 */
@Repository
public class DepotPlansPartagesJdbc implements DepotPlansPartages {

    private static final String NOMINATIONS = "select n.identifiant, n.etablissement, n.plan_id, n.usager_id, "
            + "n.partenaire_id, n.role, n.personne_ressource, n.nomme_par, n.nomme_le, r.retire_par, r.retire_le, "
            + "r.motif from partenaire_au_plan n left join retrait_partenaire_au_plan r on r.nomination_id = "
            + "n.identifiant where n.etablissement = :etab ";
    private static final String ACCES = "select a.identifiant, a.etablissement, a.nomination_id, a.plan_id, "
            + "a.usager_id, a.partenaire_id, a.portee, a.jusqu_au, a.accorde_par, a.accorde_le, r.retire_par, "
            + "r.retire_le, r.motif from acces_partenaire_au_plan a left join retrait_acces_partenaire_au_plan r "
            + "on r.acces_id = a.identifiant where a.etablissement = :etab ";

    private static final String CONSULTATIONS = "select identifiant, etablissement, acces_id, plan_id, usager_id, "
            + "compte, consulte_le, version from consultation_plan_partenaire where etablissement = :etab ";
    private static final Upsert RETRAIT_DE_NOMINATION = retrait("retrait_partenaire_au_plan", "nomination_id");
    private static final Upsert RETRAIT_D_ACCES = retrait("retrait_acces_partenaire_au_plan", "acces_id");


    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotPlansPartagesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    @Override
    @Transactional
    public void nommer(PartenaireAuPlan nomination) {
        jdbc.update("insert into partenaire_au_plan (identifiant, etablissement, plan_id, usager_id, partenaire_id, "
                        + "role, personne_ressource, nomme_par, nomme_le) values (:id, :etab, :plan, :usager, "
                        + ":partenaire, :role, :personne, :par, :le)",
                vise(nomination.identifiant(), nomination.etablissement(), nomination.vise())
                        .addValue("partenaire", nomination.partenaire())
                        .addValue("role", nomination.engagement().role())
                        .addValue("personne", nomination.engagement().personneRessource().orElse(null))
                        .addValue("par", nomination.nomination().par())
                        .addValue("le", utc(nomination.nomination().le())));
    }

    @Override
    @Transactional
    public boolean retirer(PartenaireAuPlan retiree) {
        return retirer(RETRAIT_DE_NOMINATION, retiree.identifiant(), retiree.etablissement(), retiree.vise(),
                retiree.retrait().orElseThrow());
    }

    @Override
    @Transactional
    public void accorder(AccesAuPlan acces) {
        jdbc.update("insert into acces_partenaire_au_plan (identifiant, etablissement, nomination_id, plan_id, "
                        + "usager_id, partenaire_id, portee, jusqu_au, accorde_par, accorde_le) values (:id, :etab, "
                        + ":nomination, :plan, :usager, :partenaire, :portee, :jusquau, :par, :le)",
                vise(acces.identifiant(), acces.etablissement(), acces.vise())
                        .addValue("nomination", acces.nomination()).addValue("partenaire", acces.partenaire())
                        .addValue("portee", acces.lecture().portee().name())
                        .addValue("jusquau", acces.lecture().jusquAu())
                        .addValue("par", acces.accord().par()).addValue("le", utc(acces.accord().le())));
    }

    @Override
    @Transactional
    public boolean retirer(AccesAuPlan retire) {
        return retirer(RETRAIT_D_ACCES, retire.identifiant(), retire.etablissement(), retire.vise(),
                retire.retrait().orElseThrow());
    }

    @Override
    @Transactional
    public void consigner(ConsultationDuPlanPartage consultation) {
        jdbc.update("insert into consultation_plan_partenaire (identifiant, etablissement, acces_id, plan_id, "
                        + "usager_id, compte, consulte_le, version) values (:id, :etab, :acces, :plan, :usager, "
                        + ":compte, :le, :version)",
                vise(consultation.identifiant(), consultation.etablissement(), consultation.vise())
                        .addValue("acces", consultation.acces()).addValue("compte", consultation.compte())
                        .addValue("le", utc(consultation.le())).addValue("version", consultation.version()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PartenaireAuPlan> nomination(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query(NOMINATIONS + "and n.identifiant = :id", etab(contexte).addValue("id", identifiant),
                this::nomination).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AccesAuPlan> acces(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query(ACCES + "and a.identifiant = :id", etab(contexte).addValue("id", identifiant),
                this::acces).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PartenaireAuPlan> nominationsDuPlan(ContexteAutorisation contexte, UUID plan) {
        return jdbc.query(NOMINATIONS + "and n.plan_id = :plan order by n.nomme_le, n.identifiant",
                etab(contexte).addValue("plan", plan), this::nomination);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccesAuPlan> accesDuPlan(ContexteAutorisation contexte, UUID plan) {
        return jdbc.query(ACCES + "and a.plan_id = :plan order by a.accorde_le, a.identifiant",
                etab(contexte).addValue("plan", plan), this::acces);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccesAuPlan> accesDuPartenaire(ContexteAutorisation contexte, UUID partenaire) {
        return jdbc.query(ACCES + "and a.partenaire_id = :partenaire order by a.accorde_le, a.identifiant",
                etab(contexte).addValue("partenaire", partenaire), this::acces);
    }

    @Override
    @Transactional(readOnly = true)
    public DeLUsager deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        MapSqlParameterSource parametres = etab(contexte).addValue("usager", usager.valeur());
        return new DeLUsager(
                jdbc.query(NOMINATIONS + "and n.usager_id = :usager order by n.nomme_le, n.identifiant", parametres,
                        this::nomination),
                jdbc.query(ACCES + "and a.usager_id = :usager order by a.accorde_le, a.identifiant", parametres,
                        this::acces),
                jdbc.query(CONSULTATIONS + "and usager_id = :usager order by consulte_le desc, identifiant",
                        parametres, this::consultation));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConsultationDuPlanPartage> consultationsDuPlan(ContexteAutorisation contexte, UUID plan) {
        return jdbc.query(CONSULTATIONS + "and plan_id = :plan order by consulte_le desc, identifiant",
                etab(contexte).addValue("plan", plan), this::consultation);
    }

    private ConsultationDuPlanPartage consultation(ResultSet ligne, int rang) throws SQLException {
        return new ConsultationDuPlanPartage(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")), dialecte.lireUuid(ligne, "acces_id"),
                vise(ligne), ligne.getString("compte"), instant(ligne, "consulte_le"), ligne.getInt("version"));
    }

    /** Un retrait, inscrit une fois sous sa clé primaire : la seconde inscription n'écrit rien. */
    private static Upsert retrait(String table, String cle) {
        return Upsert.dans(table).colonne(cle, ":id").colonne("etablissement", ":etab").colonne("usager_id", ":usager")
                .colonne("retire_par", ":par").colonne("retire_le", ":le").colonne("motif", ":motif")
                .surChaqueCle(List.of(cle)).neRienFaire();
    }

    /** Inscrit le retrait une fois : la clé primaire l'interdit une seconde. */
    private boolean retirer(Upsert insertion, UUID identifiant, IdentifiantEtablissement etablissement,
                            PlanVise vise, RetraitAuPlan retrait) {
        return jdbc.update(dialecte.upsert(insertion), vise(identifiant, etablissement, vise).addValue("par", retrait.par())
                        .addValue("le", utc(retrait.le())).addValue("motif", retrait.motif())) == 1;
    }

    private MapSqlParameterSource vise(UUID identifiant, IdentifiantEtablissement etablissement,
                                              PlanVise vise) {
        return new MapSqlParameterSource("id", identifiant).addValue("etab", etablissement.code())
                .addValue("plan", vise.plan()).addValue("usager", vise.usager().valeur());
    }

    private static MapSqlParameterSource etab(ContexteAutorisation contexte) {
        return new MapSqlParameterSource("etab", contexte.etablissement().code());
    }

    private PartenaireAuPlan nomination(ResultSet ligne, int rang) throws SQLException {
        return new PartenaireAuPlan(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")), vise(ligne),
                new PartenaireAuPlan.Engagement(dialecte.lireUuid(ligne, "partenaire_id"), ligne.getString("role"),
                        Optional.ofNullable(ligne.getString("personne_ressource"))),
                new InscriptionAuPlan(ligne.getString("nomme_par"), instant(ligne, "nomme_le")), retrait(ligne));
    }

    private AccesAuPlan acces(ResultSet ligne, int rang) throws SQLException {
        return new AccesAuPlan(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                dialecte.lireUuid(ligne, "nomination_id"), vise(ligne),
                dialecte.lireUuid(ligne, "partenaire_id"),
                new AccesAuPlan.Lecture(PorteeDeLaLecture.valueOf(ligne.getString("portee")),
                        ligne.getObject("jusqu_au", LocalDate.class)),
                new InscriptionAuPlan(ligne.getString("accorde_par"), instant(ligne, "accorde_le")), retrait(ligne));
    }

    private PlanVise vise(ResultSet ligne) throws SQLException {
        return new PlanVise(dialecte.lireUuid(ligne, "plan_id"),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")));
    }

    private static Optional<RetraitAuPlan> retrait(ResultSet ligne) throws SQLException {
        String par = ligne.getString("retire_par");
        return par == null ? Optional.empty()
                : Optional.of(new RetraitAuPlan(par, instant(ligne, "retire_le"), ligne.getString("motif")));
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
