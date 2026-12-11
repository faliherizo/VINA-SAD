package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.intervention.BrouillonDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.DepotBrouillonsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.DepotGabaritsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritUtilise;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.intervention.StatutDeBrouillon;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import com.fasterxml.jackson.core.type.TypeReference;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des brouillons et des gabarits de notes (critères 4.5 et 4.9, Liquibase 100, ADR-0057).
 * Toute lecture est bornée à l'établissement; un brouillon clos et une version de gabarit ne se modifient
 * plus — la base le garantit par déclencheur.
 */
@Repository
public class DepotNotesProgressivesJdbc implements DepotBrouillonsDeNotes, DepotGabaritsDeNotes {

    private static final TypeReference<ApplicabiliteLue> APPLICABILITE = new TypeReference<>() {
    };

    private final NamedParameterJdbcTemplate jdbc;
    private final DepotInterventions interventions;
    private final DialecteSql dialecte;

    public DepotNotesProgressivesJdbc(NamedParameterJdbcTemplate jdbc, DepotInterventions interventions,
            DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
        this.interventions = interventions;
    }

    /** La règle d'applicabilité telle que conservée, dimension par dimension. */
    record ApplicabiliteLue(Set<String> professions, Set<String> roles, Set<String> services,
                            Set<String> programmes, Set<String> territoires, Set<String> contextes) {
    }

    @Override
    @Transactional
    public void enregistrer(BrouillonDeNote brouillon) {
        MapSqlParameterSource parametres = parametres(brouillon);
        // Seul un brouillon EN_COURS se réécrit. Deux requêtes concurrentes (une sauvegarde automatique pendant
        // l'inscription) liraient sinon le même brouillon ouvert, et la seconde heurterait le déclencheur de la base
        // (500, relevé par le balayage d'intrusion du 2026-12-10) : elle reçoit ici le refus métier du domaine.
        int modifies = jdbc.update("update note_brouillon set modifie_a = :modifie, type_valeur_id = :type, "
                + "service_valeur_id = :service, texte = :texte, duree_minutes = :duree, realisee_a = :realisee, "
                + "statut = :statut, note_id = :note, clos_a = :clos where identifiant = :identifiant "
                + "and etablissement = :etablissement and statut = 'EN_COURS'", parametres);
        if (modifies == 0) {
            refuserSiDejaClos(parametres);
            jdbc.update("insert into note_brouillon (identifiant, etablissement, usager_id, auteur, gabarit, "
                    + "gabarit_version, ouvert_a, modifie_a, type_valeur_id, service_valeur_id, texte, duree_minutes, "
                    + "realisee_a, statut, note_id, clos_a) values (:identifiant, :etablissement, :usager, :auteur, "
                    + ":gabarit, :gabaritVersion, :ouvert, :modifie, :type, :service, :texte, :duree, :realisee, "
                    + ":statut, :note, :clos)", parametres);
        }
    }

    private void refuserSiDejaClos(MapSqlParameterSource parametres) {
        List<String> statuts = jdbc.queryForList("select statut from note_brouillon where identifiant = :identifiant "
                + "and etablissement = :etablissement", parametres, String.class);
        if (statuts.isEmpty()) {
            return;
        }
        throw StatutDeBrouillon.valueOf(statuts.getFirst()) == StatutDeBrouillon.INSCRIT
                ? new RegleMetierViolee("refus.domaine.intervention.brouillon-deja-inscrit-en-note",
                "Ce brouillon est déjà inscrit en note : il ne se modifie plus.")
                : new RegleMetierViolee("refus.domaine.intervention.brouillon-supprime",
                "Ce brouillon a été supprimé : il ne se reprend plus.");
    }

    @Override
    @Transactional
    public void inscrire(BrouillonDeNote brouillon, NoteIntervention note) {
        interventions.consigner(note);
        enregistrer(brouillon);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BrouillonDeNote> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query("select * from note_brouillon where identifiant = :identifiant "
                        + "and etablissement = :etablissement",
                new MapSqlParameterSource("identifiant", identifiant)
                        .addValue("etablissement", contexte.etablissement().code()),
                (ligne, rang) -> brouillon(ligne)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<BrouillonDeNote> enCoursDe(ContexteAutorisation contexte, IdentifiantUsager usager, String auteur,
                                           int limite) {
        return jdbc.query("select * from note_brouillon where etablissement = :etablissement and usager_id = :usager "
                        + "and auteur = :auteur and statut = 'EN_COURS' order by modifie_a desc "
                        + dialecte.limiter(":limite"),
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("usager", usager.valeur()).addValue("auteur", auteur).addValue("limite", limite),
                (ligne, rang) -> brouillon(ligne));
    }

    @Override
    @Transactional
    public void definir(GabaritDeNote gabarit) {
        Applicabilite regle = gabarit.applicabilite();
        jdbc.update("insert into gabarit_de_note (identifiant, etablissement, code, version, libelle, type_valeur_id, "
                        + "texte, applicabilite, actif, defini_par, defini_a) values (:identifiant, :etablissement, "
                        + ":code, :version, :libelle, :type, :texte, :applicabilite, :actif, :par, :le)",
                new MapSqlParameterSource("identifiant", gabarit.identifiant())
                        .addValue("etablissement", gabarit.etablissement().code())
                        .addValue("code", gabarit.code())
                        .addValue("version", gabarit.version())
                        .addValue("libelle", gabarit.libelle())
                        .addValue("type", dialecte.versBase(gabarit.type() == null ? null : gabarit.type().valeur()), dialecte.typeUuid())
                        .addValue("texte", gabarit.texte())
                        .addValue("applicabilite", DocumentsJson.ecrire(new ApplicabiliteLue(regle.professions(),
                                regle.roles(), regle.services(), regle.programmes(), regle.territoires(),
                                regle.contextes())))
                        .addValue("actif", gabarit.actif())
                        .addValue("par", gabarit.definiPar())
                        .addValue("le", InstantsEnBase.versBase(gabarit.definiA())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<GabaritDeNote> enVigueur(IdentifiantEtablissement etablissement) {
        return jdbc.query("select * from gabarit_de_note g where g.etablissement = :etablissement and g.version = "
                        + "(select max(d.version) from gabarit_de_note d where d.etablissement = g.etablissement "
                        + "and d.code = g.code) order by g.libelle, g.code",
                new MapSqlParameterSource("etablissement", etablissement.code()), (ligne, rang) -> gabarit(ligne));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<GabaritDeNote> enVigueur(IdentifiantEtablissement etablissement, String code) {
        return jdbc.query("select * from gabarit_de_note where etablissement = :etablissement and code = :code "
                        + "order by version desc " + dialecte.limiter("1"),
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("code", code),
                (ligne, rang) -> gabarit(ligne)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<GabaritDeNote> versions(IdentifiantEtablissement etablissement, String code) {
        return jdbc.query("select * from gabarit_de_note where etablissement = :etablissement and code = :code "
                        + "order by version desc",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("code", code),
                (ligne, rang) -> gabarit(ligne));
    }

    private MapSqlParameterSource parametres(BrouillonDeNote brouillon) {
        BrouillonDeNote.Contenu contenu = brouillon.contenu();
        return new MapSqlParameterSource("identifiant", brouillon.identifiant())
                .addValue("etablissement", brouillon.etablissement().code())
                .addValue("usager", brouillon.usager().valeur())
                .addValue("auteur", brouillon.auteur())
                .addValue("gabarit", brouillon.gabarit().map(GabaritUtilise::code).orElse(null), Types.VARCHAR)
                .addValue("gabaritVersion", brouillon.gabarit().map(GabaritUtilise::version).orElse(null),
                        Types.INTEGER)
                .addValue("ouvert", InstantsEnBase.versBase(brouillon.ouvertA()))
                .addValue("modifie", InstantsEnBase.versBase(brouillon.modifieA()))
                .addValue("type", dialecte.versBase(contenu.type() == null ? null : contenu.type().valeur()), dialecte.typeUuid())
                .addValue("service", dialecte.versBase(contenu.service() == null ? null : contenu.service().valeur()), dialecte.typeUuid())
                .addValue("texte", contenu.texte())
                .addValue("duree", contenu.dureeMinutes(), Types.INTEGER)
                .addValue("realisee", contenu.realiseeA() == null ? null : InstantsEnBase.versBase(contenu.realiseeA()),
                        Types.TIMESTAMP)
                .addValue("statut", brouillon.statut().name())
                .addValue("note", dialecte.versBase(brouillon.note().orElse(null)), dialecte.typeUuid())
                .addValue("clos", brouillon.closA().map(InstantsEnBase::versBase).orElse(null), Types.TIMESTAMP);
    }

    private BrouillonDeNote brouillon(ResultSet ligne) throws SQLException {
        UUID type = dialecte.lireUuid(ligne, "type_valeur_id");
        UUID service = dialecte.lireUuid(ligne, "service_valeur_id");
        return BrouillonDeNote.reconstituer(new BrouillonDeNote.Etat(
                dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                ligne.getString("auteur"),
                gabaritUtilise(ligne),
                InstantsEnBase.lire(ligne, "ouvert_a"),
                InstantsEnBase.lire(ligne, "modifie_a"),
                new BrouillonDeNote.Contenu(type == null ? null : new IdentifiantValeur(type), ligne.getString("texte"),
                        ligne.getObject("duree_minutes", Integer.class), InstantsEnBase.lireFacultatif(ligne, "realisee_a"),
                        service == null ? null : new IdentifiantValeur(service)),
                StatutDeBrouillon.valueOf(ligne.getString("statut")),
                dialecte.lireUuid(ligne, "note_id"),
                InstantsEnBase.lireFacultatif(ligne, "clos_a")));
    }

    /** La version du gabarit d'origine; la base garantit que code et version vont ensemble (Liquibase 258). */
    private static GabaritUtilise gabaritUtilise(ResultSet ligne) throws SQLException {
        String code = ligne.getString("gabarit");
        return code == null ? null : new GabaritUtilise(code, ligne.getInt("gabarit_version"));
    }

    private GabaritDeNote gabarit(ResultSet ligne) throws SQLException {
        UUID type = dialecte.lireUuid(ligne, "type_valeur_id");
        ApplicabiliteLue regle = DocumentsJson.lire(ligne.getString("applicabilite"), APPLICABILITE);
        return new GabaritDeNote(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("code"),
                ligne.getInt("version"), ligne.getString("libelle"), type == null ? null : new IdentifiantValeur(type),
                ligne.getString("texte"), new Applicabilite(regle.professions(), regle.roles(), regle.services(),
                regle.programmes(), regle.territoires(), regle.contextes()), ligne.getBoolean("actif"),
                ligne.getString("defini_par"), InstantsEnBase.lire(ligne, "defini_a"));
    }
}
