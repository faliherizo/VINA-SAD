package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plan.ActivationDeGabarit;
import ca.vinaitsolution.telesoin.domain.plan.ChampDuGabarit;
import ca.vinaitsolution.telesoin.domain.plan.DepotGabaritsDePlan;
import ca.vinaitsolution.telesoin.domain.plan.GabaritDePlan;
import ca.vinaitsolution.telesoin.domain.plan.NatureDeChamp;
import ca.vinaitsolution.telesoin.domain.plan.NatureDeSection;
import ca.vinaitsolution.telesoin.domain.plan.ReferenceDeGabarit;
import ca.vinaitsolution.telesoin.domain.plan.SectionDuGabarit;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import com.fasterxml.jackson.core.type.TypeReference;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des gabarits de plan et de leurs activations (critère 4.2, Liquibase 193, ADR-0142). On n'y fait
 * qu'insérer : la base refuse toute réécriture. La structure se range en JSON, relue en objets du domaine — qui la
 * revérifient —; les valeurs passent en paramètres liés, aucune n'est concaténée.
 */
@Repository
public class DepotGabaritsDePlanJdbc implements DepotGabaritsDePlan {

    private static final String COLONNES = "select identifiant, etablissement, code, version, libelle_fr, libelle_en, "
            + "source, a_confirmer, sections, defini_par, defini_a from gabarit_de_plan where etablissement = "
            + ":etablissement";
    private static final String DERNIERES_ACTIVATIONS = "select a.etablissement, a.type_valeur_id, a.gabarit_code, "
            + "a.gabarit_version, a.active_par, a.active_a from gabarit_de_plan_activation a "
            + "where a.etablissement = :etablissement and a.numero = (select max(d.numero) "
            + "from gabarit_de_plan_activation d where d.etablissement = a.etablissement "
            + "and d.type_valeur_id = a.type_valeur_id)";
    private static final TypeReference<List<SectionLue>> SECTIONS = new TypeReference<>() {
    };

    /** Un champ tel que la colonne JSON le range. */
    record ChampLu(String code, String fr, String en, String nature, boolean obligatoire) {
    }

    /** Une section telle que la colonne JSON la range. */
    record SectionLue(String code, String fr, String en, String nature, boolean obligatoire, String clotureFr,
                      String clotureEn, List<ChampLu> champs) {
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotGabaritsDePlanJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void definir(GabaritDePlan gabarit) {
        GabaritDePlan.Presentation presentation = gabarit.presentation();
        try {
            jdbc.update("insert into gabarit_de_plan (identifiant, etablissement, code, version, libelle_fr, libelle_en, "
                    + "source, a_confirmer, sections, defini_par, defini_a) values (:identifiant, :etablissement, "
                    + ":code, :version, :fr, :en, :source, :aConfirmer, :sections, :par, :le)",
                    new MapSqlParameterSource("identifiant", gabarit.identifiant())
                            .addValue("etablissement", gabarit.etablissement().code())
                            .addValue("code", gabarit.code())
                            .addValue("version", gabarit.version())
                            .addValue("fr", presentation.libelles().francais())
                            .addValue("en", presentation.libelles().anglais(), Types.VARCHAR)
                            .addValue("source", presentation.source().orElse(null), Types.VARCHAR)
                            .addValue("aConfirmer", presentation.estAConfirmer())
                            .addValue("sections", DocumentsJson.ecrire(gabarit.sections().stream()
                                    .map(DepotGabaritsDePlanJdbc::section).toList()))
                            .addValue("par", gabarit.definition().par())
                            .addValue("le", LocalDateTime.ofInstant(gabarit.definition().le(), ZoneOffset.UTC)));
        } catch (DuplicateKeyException concurrent) {
            throw new RegleMetierViolee("refus.infrastructure.persistance.gabarit-de-plan-importe-entre-temps",
                    "Une autre version de ce gabarit vient d'être importée : relisez les gabarits avant d'importer.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<GabaritDePlan> versions(IdentifiantEtablissement etablissement) {
        return jdbc.query(COLONNES + " order by code, version", parametres(etablissement),
                this::gabarit);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<GabaritDePlan> enVigueur(IdentifiantEtablissement etablissement, String code) {
        return jdbc.query(COLONNES + " and code = :code order by version desc " + dialecte.limiter("1"),
                parametres(etablissement).addValue("code", code), this::gabarit).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<GabaritDePlan> version(IdentifiantEtablissement etablissement, ReferenceDeGabarit reference) {
        return jdbc.query(COLONNES + " and code = :code and version = :version", parametres(etablissement)
                        .addValue("code", reference.code()).addValue("version", reference.version()),
                this::gabarit).stream().findFirst();
    }

    @Override
    @Transactional
    public void activer(ActivationDeGabarit activation) {
        jdbc.update("insert into gabarit_de_plan_activation (etablissement, type_valeur_id, gabarit_code, "
                + "gabarit_version, active_par, active_a) values (:etablissement, :type, :code, :version, :par, :le)",
                parametres(activation.etablissement()).addValue("type", activation.type().valeur())
                        .addValue("code", activation.gabarit().map(ReferenceDeGabarit::code).orElse(null),
                                Types.VARCHAR)
                        .addValue("version", activation.gabarit().map(ReferenceDeGabarit::version).orElse(null),
                                Types.INTEGER)
                        .addValue("par", activation.definition().par())
                        .addValue("le", LocalDateTime.ofInstant(activation.definition().le(), ZoneOffset.UTC)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ActivationDeGabarit> activations(IdentifiantEtablissement etablissement) {
        return jdbc.query(DERNIERES_ACTIVATIONS + " order by a.numero", parametres(etablissement),
                this::activation);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<GabaritDePlan> applicable(IdentifiantEtablissement etablissement, IdentifiantValeur type) {
        return jdbc.query(DERNIERES_ACTIVATIONS + " and a.type_valeur_id = :type", parametres(etablissement)
                        .addValue("type", type.valeur()), this::activation).stream().findFirst()
                .flatMap(ActivationDeGabarit::gabarit).flatMap(reference -> version(etablissement, reference));
    }

    private static MapSqlParameterSource parametres(IdentifiantEtablissement etablissement) {
        return new MapSqlParameterSource("etablissement", etablissement.code());
    }

    private static SectionLue section(SectionDuGabarit section) {
        return new SectionLue(section.code(), section.libelles().francais(), section.libelles().anglais(),
                section.nature().name(), section.estObligatoire(),
                section.cloture().map(Libelles::francais).orElse(null),
                section.cloture().map(Libelles::anglais).orElse(null),
                section.champs().stream().map(champ -> new ChampLu(champ.code(), champ.libelles().francais(),
                        champ.libelles().anglais(), champ.nature().name(), champ.estObligatoire())).toList());
    }

    private static SectionDuGabarit section(SectionLue lue) {
        Optional<Libelles> cloture = Optional.ofNullable(lue.clotureFr())
                .map(francais -> new Libelles(francais, lue.clotureEn()));
        return new SectionDuGabarit(lue.code(), new Libelles(lue.fr(), lue.en()), NatureDeSection.valueOf(lue.nature()),
                lue.obligatoire(), lue.champs().stream().map(champ -> new ChampDuGabarit(champ.code(),
                new Libelles(champ.fr(), champ.en()), NatureDeChamp.valueOf(champ.nature()), champ.obligatoire()))
                .toList(), cloture);
    }

    private GabaritDePlan gabarit(ResultSet ligne, int rang) throws SQLException {
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(ligne.getString("etablissement"));
        return new GabaritDePlan(dialecte.lireUuid(ligne, "identifiant"), etablissement,
                new ReferenceDeGabarit(ligne.getString("code"), ligne.getInt("version")),
                new GabaritDePlan.Presentation(new Libelles(ligne.getString("libelle_fr"),
                        ligne.getString("libelle_en")), Optional.ofNullable(ligne.getString("source")),
                        ligne.getBoolean("a_confirmer")),
                DocumentsJson.lire(ligne.getString("sections"), SECTIONS).stream()
                        .map(DepotGabaritsDePlanJdbc::section).toList(),
                new SignatureDeVersion(ligne.getString("defini_par"),
                        ligne.getObject("defini_a", LocalDateTime.class).toInstant(ZoneOffset.UTC)));
    }

    private ActivationDeGabarit activation(ResultSet ligne, int rang) throws SQLException {
        String code = ligne.getString("gabarit_code");
        Optional<ReferenceDeGabarit> gabarit = code == null ? Optional.empty()
                : Optional.of(new ReferenceDeGabarit(code, ligne.getInt("gabarit_version")));
        return new ActivationDeGabarit(new IdentifiantEtablissement(ligne.getString("etablissement")),
                new IdentifiantValeur(dialecte.lireUuid(ligne, "type_valeur_id")), gabarit,
                new SignatureDeVersion(ligne.getString("active_par"),
                        ligne.getObject("active_a", LocalDateTime.class).toInstant(ZoneOffset.UTC)));
    }
}
