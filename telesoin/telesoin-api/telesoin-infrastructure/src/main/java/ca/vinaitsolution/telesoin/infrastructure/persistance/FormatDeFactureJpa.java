package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.DescriptionDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.FormatDeFacture;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import com.fasterxml.jackson.core.type.TypeReference;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une version d'un format d'import des factures (critère 9.1; ADR-0110, Liquibase 146), en ajout seul. La description
 * est un document JSON, relu par le domaine, qui le valide à nouveau.
 */
@Entity
@Immutable
@Table(name = "format_de_facture")
public class FormatDeFactureJpa extends EntiteAIdentifiantAttribue<UUID> {

    private static final TypeReference<DescriptionDeFormat> DESCRIPTION = new TypeReference<>() {
    };

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "partenaire_id")
    private UUID partenaire;

    @Column(name = "numero", nullable = false)
    private int numero;

    @Column(name = "nom", length = 80, nullable = false)
    private String nom;

    @Column(name = "description", nullable = false, columnDefinition = "text")
    private String description;

    @Column(name = "cree_par", length = 128, nullable = false)
    private String creePar;

    @Column(name = "cree_le", nullable = false)
    private Instant creeLe;

    protected FormatDeFactureJpa() {
    }

    static FormatDeFactureJpa de(FormatDeFacture version) {
        FormatDeFactureJpa ligne = new FormatDeFactureJpa();
        ligne.identifiant = version.identifiant();
        ligne.etablissement = version.etablissement().code();
        ligne.partenaire = version.prestataire().orElse(null);
        ligne.numero = version.numero();
        ligne.nom = version.nom();
        ligne.description = DocumentsJson.ecrire(version.description());
        ligne.creePar = version.creePar();
        ligne.creeLe = version.creeLe();
        return ligne;
    }

    FormatDeFacture versDomaine() {
        return new FormatDeFacture(identifiant, new IdentifiantEtablissement(etablissement),
                Optional.ofNullable(partenaire), numero, nom, DocumentsJson.lire(description, DESCRIPTION), creePar,
                creeLe);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
