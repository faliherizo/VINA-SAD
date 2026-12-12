package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plan.CiblageDuTypeDePlan;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une définition du ciblage d'un type de plan (critère 4.9, Liquibase 099), en ajout seul : la plus récente de chaque
 * type fait foi. Ses codes sont rangés à part, une ligne par dimension et par code ({@link CodeDeCiblageJpa}).
 */
@Entity
@Immutable
@Table(name = "type_de_plan_ciblage")
public class CiblageDuTypeDePlanJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "type_valeur_id", nullable = false)
    private UUID typeValeurId;

    @Column(name = "defini_par", length = 128, nullable = false)
    private String definiPar;

    @Column(name = "defini_a", nullable = false)
    private Instant definiA;

    protected CiblageDuTypeDePlanJpa() {
    }

    static CiblageDuTypeDePlanJpa de(UUID identifiant, CiblageDuTypeDePlan ciblage, SignatureDeVersion signature) {
        CiblageDuTypeDePlanJpa ligne = new CiblageDuTypeDePlanJpa();
        ligne.identifiant = identifiant;
        ligne.etablissement = ciblage.etablissement().code();
        ligne.typeValeurId = ciblage.type().valeur();
        ligne.definiPar = signature.par();
        ligne.definiA = signature.le();
        return ligne;
    }

    CiblageDuTypeDePlan versDomaine(Applicabilite applicabilite) {
        return new CiblageDuTypeDePlan(new IdentifiantEtablissement(etablissement), new IdentifiantValeur(typeValeurId),
                applicabilite, Optional.of(new SignatureDeVersion(definiPar, definiA)));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
