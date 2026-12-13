package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.usager.ChampRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EcritureDesDatesRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EncodageRsipa;
import ca.vinaitsolution.telesoin.domain.usager.FormatDImportRsipa;
import ca.vinaitsolution.telesoin.domain.usager.SeparateurRsipa;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.hibernate.annotations.Immutable;

/**
 * Une version du format d'import du RSIPA (addenda 1, Q13; Liquibase 220; ADR-0177), en ajout seul : la clé
 * (établissement, version) refuse deux descriptions du même numéro. Chaque renseignement a sa colonne, nommée d'après
 * lui : {@code colonne_} suivi du nom du champ; un champ ajouté au domaine gagne sa colonne ici et en base.
 */
@Entity
@Immutable
@Table(name = "format_import_rsipa")
@IdClass(FormatImportRsipaJpa.Cle.class)
public class FormatImportRsipaJpa extends EntiteAIdentifiantAttribue<FormatImportRsipaJpa.Cle> {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "version")
    private int version;

    @Column(name = "encodage", length = 16, nullable = false)
    private String encodage;

    @Column(name = "separateur", length = 16, nullable = false)
    private String separateur;

    @Column(name = "ecriture_des_dates", length = 16, nullable = false)
    private String ecritureDesDates;

    @Column(name = "systeme_source", length = 32, nullable = false)
    private String systemeSource;

    @Column(name = "colonne_nam", length = 60)
    private String colonneNam;

    @Column(name = "colonne_identifiant_source", length = 60)
    private String colonneIdentifiantSource;

    @Column(name = "colonne_nom", length = 60)
    private String colonneNom;

    @Column(name = "colonne_date_evaluation", length = 60, nullable = false)
    private String colonneDateEvaluation;

    @Column(name = "colonne_profil_iso_smaf", length = 60, nullable = false)
    private String colonneProfilIsoSmaf;

    @Column(name = "colonne_score_smaf", length = 60)
    private String colonneScoreSmaf;

    @Column(name = "colonne_type_evaluation", length = 60)
    private String colonneTypeEvaluation;

    @Column(name = "colonne_numero_evaluation", length = 60)
    private String colonneNumeroEvaluation;

    @Column(name = "colonne_sommaire_oemc", length = 60)
    private String colonneSommaireOemc;

    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    @Column(name = "declaree_par", length = 128, nullable = false)
    private String declareePar;

    @Column(name = "declaree_le", nullable = false)
    private Instant declareeLe;

    protected FormatImportRsipaJpa() {
    }

    static FormatImportRsipaJpa de(IdentifiantEtablissement etablissement, FormatDImportRsipa format) {
        FormatDImportRsipa.Structure structure = format.structure();
        FormatDImportRsipa.Declaration declaration = format.declaration().orElseThrow();
        Map<ChampRsipa, String> colonnes = format.colonnes();
        FormatImportRsipaJpa ligne = new FormatImportRsipaJpa();
        ligne.etablissement = etablissement.code();
        ligne.version = format.version();
        ligne.encodage = structure.encodage().name();
        ligne.separateur = structure.separateur().name();
        ligne.ecritureDesDates = structure.dates().name();
        ligne.systemeSource = structure.systemeSource();
        ligne.colonneNam = colonnes.get(ChampRsipa.NAM);
        ligne.colonneIdentifiantSource = colonnes.get(ChampRsipa.IDENTIFIANT_SOURCE);
        ligne.colonneNom = colonnes.get(ChampRsipa.NOM);
        ligne.colonneDateEvaluation = colonnes.get(ChampRsipa.DATE_EVALUATION);
        ligne.colonneProfilIsoSmaf = colonnes.get(ChampRsipa.PROFIL_ISO_SMAF);
        ligne.colonneScoreSmaf = colonnes.get(ChampRsipa.SCORE_SMAF);
        ligne.colonneTypeEvaluation = colonnes.get(ChampRsipa.TYPE_EVALUATION);
        ligne.colonneNumeroEvaluation = colonnes.get(ChampRsipa.NUMERO_EVALUATION);
        ligne.colonneSommaireOemc = colonnes.get(ChampRsipa.SOMMAIRE_OEMC);
        ligne.motif = declaration.motif();
        ligne.declareePar = declaration.par();
        ligne.declareeLe = declaration.le();
        return ligne;
    }

    FormatDImportRsipa versDomaine() {
        Map<ChampRsipa, String> colonnes = new EnumMap<>(ChampRsipa.class);
        colonnes.put(ChampRsipa.NAM, colonneNam);
        colonnes.put(ChampRsipa.IDENTIFIANT_SOURCE, colonneIdentifiantSource);
        colonnes.put(ChampRsipa.NOM, colonneNom);
        colonnes.put(ChampRsipa.DATE_EVALUATION, colonneDateEvaluation);
        colonnes.put(ChampRsipa.PROFIL_ISO_SMAF, colonneProfilIsoSmaf);
        colonnes.put(ChampRsipa.SCORE_SMAF, colonneScoreSmaf);
        colonnes.put(ChampRsipa.TYPE_EVALUATION, colonneTypeEvaluation);
        colonnes.put(ChampRsipa.NUMERO_EVALUATION, colonneNumeroEvaluation);
        colonnes.put(ChampRsipa.SOMMAIRE_OEMC, colonneSommaireOemc);
        return new FormatDImportRsipa(version, new FormatDImportRsipa.Structure(EncodageRsipa.valueOf(encodage),
                SeparateurRsipa.valueOf(separateur), EcritureDesDatesRsipa.valueOf(ecritureDesDates), systemeSource),
                colonnes, Optional.of(new FormatDImportRsipa.Declaration(motif, declareePar, declareeLe)));
    }

    @Override
    public Cle getId() {
        return new Cle(etablissement, version);
    }

    /** Clé composite : l'établissement et le numéro de version. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private int version;

        public Cle() {
        }

        public Cle(String etablissement, int version) {
            this.etablissement = etablissement;
            this.version = version;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && version == cle.version;
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, version);
        }
    }
}
