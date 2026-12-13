package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.LocataireEntra;
import ca.vinaitsolution.telesoin.domain.identite.MethodeDAuthentificationDuClient;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.net.URI;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * Le fournisseur d'identités d'un établissement (Liquibase 072 et 384; ADR-0025, ADR-0249) : une ligne par
 * établissement, modifiée en place. Le secret du client n'y est jamais : seulement sa référence ({@code env:…}), que
 * la base exige ({@code ck_federation_reference_secret}).
 */
@Entity
@Table(name = "federation_etablissement")
public class ConfigurationDeFederationJpa extends EntiteAIdentifiantAttribue<String> {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Column(name = "libelle", length = 80, nullable = false)
    private String libelle;

    @Column(name = "emetteur", length = 512, nullable = false)
    private String emetteur;

    @Column(name = "identifiant_client", length = 255, nullable = false)
    private String identifiantClient;

    @Column(name = "reference_secret", length = 140, nullable = false)
    private String referenceSecret;

    @Column(name = "revendication_identifiant", length = 64, nullable = false)
    private String revendicationIdentifiant;

    /** Les portées demandées, séparées par une espace; vide si aucune au-delà de la portée minimale. */
    @Column(name = "portees", length = 1024, nullable = false)
    private String portees;

    @Column(name = "approbation_attributs", length = 512)
    private String approbationAttributs;

    @Column(name = "mfa_exigee", nullable = false)
    private boolean mfaExigee;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "modifiee_par", length = 128, nullable = false)
    private String modifieePar;

    @Column(name = "modifiee_a", nullable = false)
    private Instant modifieeA;

    @Column(name = "methode_client", length = 16, nullable = false)
    private String methodeClient;

    @Column(name = "locataire", length = 36)
    private String locataire;

    @Column(name = "lire_groupes", nullable = false)
    private boolean lireGroupes;

    protected ConfigurationDeFederationJpa() {
    }

    /** La ligne neuve de l'établissement, à décrire par {@link #decrire(ConfigurationDeFederation)}. */
    static ConfigurationDeFederationJpa de(IdentifiantEtablissement etablissement) {
        ConfigurationDeFederationJpa ligne = new ConfigurationDeFederationJpa();
        ligne.etablissement = etablissement.code();
        return ligne;
    }

    /** Remplace la description du fournisseur par celle-ci. */
    ConfigurationDeFederationJpa decrire(ConfigurationDeFederation configuration) {
        libelle = configuration.libelle();
        emetteur = configuration.emetteur().toString();
        identifiantClient = configuration.identifiantClient();
        referenceSecret = configuration.secret().valeur();
        revendicationIdentifiant = configuration.revendicationDIdentifiant();
        portees = String.join(" ", configuration.portees());
        approbationAttributs = configuration.approbationDesAttributs();
        mfaExigee = configuration.mfaExigeeDuFournisseur();
        active = configuration.active();
        modifieePar = configuration.modifieePar();
        modifieeA = configuration.modifieeA();
        methodeClient = configuration.methodeDuClient().name();
        locataire = configuration.locataire() == null ? null : configuration.locataire().valeur();
        lireGroupes = configuration.lireLesGroupes();
        return this;
    }

    ConfigurationDeFederation versDomaine() {
        return new ConfigurationDeFederation(new IdentifiantEtablissement(etablissement), libelle, URI.create(emetteur),
                identifiantClient, new ReferenceDeSecret(referenceSecret), revendicationIdentifiant,
                portees.isBlank() ? List.of() : Arrays.asList(portees.split(" ")), approbationAttributs, mfaExigee,
                active, modifieePar, modifieeA, MethodeDAuthentificationDuClient.valueOf(methodeClient),
                LocataireEntra.ouAucun(locataire), lireGroupes);
    }

    @Override
    public String getId() {
        return etablissement;
    }
}
