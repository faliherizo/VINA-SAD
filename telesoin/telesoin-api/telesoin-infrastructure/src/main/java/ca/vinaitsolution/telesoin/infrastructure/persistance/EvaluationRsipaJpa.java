package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDEvaluationRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EvaluationRsipa;
import ca.vinaitsolution.telesoin.domain.usager.ProfilIsoSmaf;
import ca.vinaitsolution.telesoin.domain.usager.ScoreSmaf;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Une évaluation du RSIPA versée au dossier (addenda 1, Q13; Liquibase 220; ADR-0177), en ajout seul : une par empreinte
 * dans l'établissement ({@code ux_evaluation_rsipa_empreinte}). Elle ne s'écrit que par
 * {@link EvaluationsRsipaRepository#verser}.
 */
@Entity
@Immutable
@Table(name = "evaluation_rsipa")
public class EvaluationRsipaJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "evaluee_le", nullable = false)
    private LocalDate evalueeLe;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(name = "profil_iso_smaf", nullable = false)
    private int profilIsoSmaf;

    @Column(name = "score_smaf", precision = 3, scale = 1)
    private BigDecimal scoreSmaf;

    @Column(name = "type_evaluation", length = 60)
    private String typeEvaluation;

    @Column(name = "numero_evaluation", length = 40)
    private String numeroEvaluation;

    @Column(name = "sommaire_oemc", length = 1000)
    private String sommaireOemc;

    @Column(name = "empreinte", length = 64, nullable = false)
    private String empreinte;

    @Column(name = "nom_du_fichier", length = 200, nullable = false)
    private String nomDuFichier;

    @Column(name = "empreinte_du_fichier", length = 64, nullable = false)
    private String empreinteDuFichier;

    @Column(name = "ligne", nullable = false)
    private int ligne;

    @Column(name = "version_du_format", nullable = false)
    private int versionDuFormat;

    @Column(name = "importee_par", length = 128, nullable = false)
    private String importeePar;

    @Column(name = "importee_le", nullable = false)
    private Instant importeeLe;

    protected EvaluationRsipaJpa() {
    }

    EvaluationRsipa versDomaine() {
        return new EvaluationRsipa(identifiant, new IdentifiantUsager(usager),
                new IdentifiantEtablissement(etablissement), new ContenuDEvaluationRsipa(evalueeLe,
                new ProfilIsoSmaf(profilIsoSmaf), Optional.ofNullable(scoreSmaf).map(ScoreSmaf::new),
                new ContenuDEvaluationRsipa.Precisions(Optional.ofNullable(typeEvaluation),
                        Optional.ofNullable(numeroEvaluation), Optional.ofNullable(sommaireOemc))),
                new EvaluationRsipa.Provenance(new EvaluationRsipa.Origine(nomDuFichier, empreinteDuFichier, ligne,
                        versionDuFormat), empreinte, importeePar, importeeLe));
    }
}
