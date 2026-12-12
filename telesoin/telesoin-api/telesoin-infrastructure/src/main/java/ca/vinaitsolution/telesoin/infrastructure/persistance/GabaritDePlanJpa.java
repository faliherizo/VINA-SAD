package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plan.GabaritDePlan;
import ca.vinaitsolution.telesoin.domain.plan.ReferenceDeGabarit;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une version d'un gabarit de plan (critère 4.2, Liquibase 193; ADR-0142), en ajout seul. La base n'admet qu'une
 * version par numéro et par code; la structure se range en JSON ({@link SectionsDuGabaritEnJson}).
 */
@Entity
@Immutable
@Table(name = "gabarit_de_plan")
public class GabaritDePlanJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "code", length = 64, nullable = false)
    private String code;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "libelle_fr", length = 120, nullable = false)
    private String libelleFr;

    @Column(name = "libelle_en", length = 120)
    private String libelleEn;

    @Column(name = "source", length = 500)
    private String source;

    @Column(name = "a_confirmer", nullable = false)
    private boolean aConfirmer;

    @Column(name = "sections", nullable = false)
    private String sections;

    @Column(name = "defini_par", length = 128, nullable = false)
    private String definiPar;

    @Column(name = "defini_a", nullable = false)
    private Instant definiA;

    protected GabaritDePlanJpa() {
    }

    static GabaritDePlanJpa de(GabaritDePlan gabarit) {
        GabaritDePlan.Presentation presentation = gabarit.presentation();
        GabaritDePlanJpa ligne = new GabaritDePlanJpa();
        ligne.identifiant = gabarit.identifiant();
        ligne.etablissement = gabarit.etablissement().code();
        ligne.code = gabarit.code();
        ligne.version = gabarit.version();
        ligne.libelleFr = presentation.libelles().francais();
        ligne.libelleEn = presentation.libelles().anglais();
        ligne.source = presentation.source().orElse(null);
        ligne.aConfirmer = presentation.estAConfirmer();
        ligne.sections = SectionsDuGabaritEnJson.ecrire(gabarit.sections());
        ligne.definiPar = gabarit.definition().par();
        ligne.definiA = gabarit.definition().le();
        return ligne;
    }

    GabaritDePlan versDomaine() {
        return new GabaritDePlan(identifiant, new IdentifiantEtablissement(etablissement),
                new ReferenceDeGabarit(code, version), new GabaritDePlan.Presentation(new Libelles(libelleFr,
                libelleEn), Optional.ofNullable(source), aConfirmer), SectionsDuGabaritEnJson.lire(sections),
                new SignatureDeVersion(definiPar, definiA));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
