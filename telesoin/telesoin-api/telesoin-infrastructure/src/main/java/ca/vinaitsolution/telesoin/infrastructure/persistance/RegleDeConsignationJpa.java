package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une définition de règle de consignation (critères 4.1 et 4.7, Liquibase 085), en ajout seul : la plus récente de
 * chaque type d'information fait foi. Ses champs d'exercice autorisés sont rangés à part
 * ({@link ChampDeRegleDeConsignationJpa}).
 */
@Entity
@Immutable
@Table(name = "regle_de_consignation")
public class RegleDeConsignationJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", length = 32, nullable = false)
    private NatureDeConsignation nature;

    @Column(name = "reference", length = 64, nullable = false)
    private String reference;

    @Column(name = "motif_correction_exige", nullable = false)
    private boolean motifCorrectionExige;

    @Column(name = "definie_par", length = 128, nullable = false)
    private String definiePar;

    @Column(name = "definie_a", nullable = false)
    private Instant definieA;

    protected RegleDeConsignationJpa() {
    }

    static RegleDeConsignationJpa de(UUID identifiant, RegleDeConsignation regle, SignatureDeVersion signature) {
        RegleDeConsignationJpa ligne = new RegleDeConsignationJpa();
        ligne.identifiant = identifiant;
        ligne.etablissement = regle.etablissement().code();
        ligne.nature = regle.nature();
        ligne.reference = regle.reference();
        ligne.motifCorrectionExige = regle.motifDeCorrectionExige();
        ligne.definiePar = signature.par();
        ligne.definieA = signature.le();
        return ligne;
    }

    RegleDeConsignation versDomaine(Set<IdentifiantValeur> champsAutorises) {
        return new RegleDeConsignation(new IdentifiantEtablissement(etablissement), nature, reference, champsAutorises,
                motifCorrectionExige, Optional.of(new SignatureDeVersion(definiePar, definieA)));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
