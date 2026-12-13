package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.Coordonnees;
import ca.vinaitsolution.telesoin.domain.partenaire.FicheDuPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Responsable;
import ca.vinaitsolution.telesoin.domain.partenaire.StatutDuPartenaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une version de la fiche d'un partenaire (critère 8.1; ADR-0047, Liquibase 092), en ajout seul : un rang par
 * partenaire, que la contrainte d'unicité de la base garde. Territoires, services et responsables sont ses lignes
 * filles.
 */
@Entity
@Immutable
@Table(name = "partenaire_version")
public class VersionDePartenaireJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "partenaire_id", nullable = false)
    private UUID partenaire;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "numero", nullable = false)
    private int numero;

    @Column(name = "nom", length = 200, nullable = false)
    private String nom;

    @Column(name = "type_valeur_id", nullable = false)
    private UUID type;

    @Column(name = "adresse", length = 300)
    private String adresse;

    @Column(name = "telephone", length = 40)
    private String telephone;

    @Column(name = "courriel", length = 200)
    private String courriel;

    @Column(name = "capacite")
    private Integer capacite;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", length = 16, nullable = false)
    private StatutDuPartenaire statut;

    @Column(name = "motif_statut", length = 500)
    private String motifStatut;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "inscrite_le", nullable = false)
    private Instant inscriteLe;

    protected VersionDePartenaireJpa() {
    }

    /** La version de ce partenaire, sous son identifiant dérivé du partenaire et du rang. */
    static VersionDePartenaireJpa de(UUID partenaire, IdentifiantEtablissement etablissement,
                                     Partenaire.Version version) {
        FicheDuPartenaire fiche = version.fiche();
        VersionDePartenaireJpa ligne = new VersionDePartenaireJpa();
        ligne.identifiant = IdentifiantsDerives.derive(partenaire, "version", version.numero());
        ligne.partenaire = partenaire;
        ligne.etablissement = etablissement.code();
        ligne.numero = version.numero();
        ligne.nom = fiche.nom();
        ligne.type = fiche.type().valeur();
        ligne.adresse = fiche.coordonnees().adresse();
        ligne.telephone = fiche.coordonnees().telephone();
        ligne.courriel = fiche.coordonnees().courriel();
        ligne.capacite = fiche.capacite().orElse(null);
        ligne.statut = fiche.statut();
        ligne.motifStatut = fiche.motif();
        ligne.auteur = version.auteur();
        ligne.inscriteLe = version.inscriteLe();
        return ligne;
    }

    /** La version relue, avec les lignes filles qui lui reviennent. */
    Partenaire.Version versDomaine(Set<String> territoires, Set<IdentifiantValeur> services,
                                   List<Responsable> responsables) {
        return new Partenaire.Version(numero, new FicheDuPartenaire(nom, new IdentifiantValeur(type),
                new Coordonnees(adresse, telephone, courriel), territoires, services, Optional.ofNullable(capacite),
                responsables, statut, motifStatut), auteur, inscriteLe);
    }

    UUID partenaire() {
        return partenaire;
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
