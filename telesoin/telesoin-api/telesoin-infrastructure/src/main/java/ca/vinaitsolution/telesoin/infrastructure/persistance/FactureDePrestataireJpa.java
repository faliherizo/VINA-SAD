package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.FactureDePrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.RapprochementDeFacture;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * L'en-tête d'une facture reçue d'un prestataire (critère 9.1; ADR-0067, Liquibase 111, 146), en ajout seul : un
 * numéro par prestataire et par établissement, que la contrainte d'unicité de la base garde. Ses lignes
 * ({@link LigneDeFactureJpa}) et la décision prise sur elle ({@link DecisionSurFactureJpa}) s'inscrivent à part.
 */
@Entity
@Immutable
@Table(name = "facture_de_prestataire")
public class FactureDePrestataireJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "partenaire_id", nullable = false)
    private UUID partenaire;

    @Column(name = "numero", length = 60, nullable = false)
    private String numero;

    @Column(name = "du", nullable = false)
    private LocalDate du;

    @Column(name = "au", nullable = false)
    private LocalDate au;

    @Column(name = "recue_par", length = 128, nullable = false)
    private String recuePar;

    @Column(name = "recue_le", nullable = false)
    private Instant recueLe;

    @Column(name = "format_id")
    private UUID format;

    protected FactureDePrestataireJpa() {
    }

    static FactureDePrestataireJpa de(FactureDePrestataire facture) {
        FactureDePrestataireJpa ligne = new FactureDePrestataireJpa();
        ligne.identifiant = facture.identifiant();
        ligne.etablissement = facture.etablissement().code();
        ligne.partenaire = facture.partenaire();
        ligne.numero = facture.numero();
        ligne.du = facture.du();
        ligne.au = facture.au();
        ligne.recuePar = facture.recuePar();
        ligne.recueLe = facture.recueLe();
        ligne.format = facture.format().orElse(null);
        return ligne;
    }

    /** La facture relue, avec ses lignes et la décision prise sur elle s'il y en a une. */
    FactureDePrestataire versDomaine(List<RapprochementDeFacture.LigneRapprochee> lignes,
                                     DecisionSurFactureJpa decision) {
        return new FactureDePrestataire(identifiant, new IdentifiantEtablissement(etablissement), partenaire, numero,
                du, au, recuePar, recueLe, lignes, Optional.ofNullable(decision).map(DecisionSurFactureJpa::versDomaine),
                Optional.ofNullable(format));
    }

    String numero() {
        return numero;
    }

    UUID partenaire() {
        return partenaire;
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
