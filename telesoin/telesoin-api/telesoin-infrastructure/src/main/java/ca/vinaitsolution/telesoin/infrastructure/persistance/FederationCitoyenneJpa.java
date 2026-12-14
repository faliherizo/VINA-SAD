package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.EchelleDeGarantie;
import ca.vinaitsolution.telesoin.domain.identite.FederationCitoyenne;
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
 * Le fournisseur d'identité citoyenne d'un établissement (Liquibase 396, 398, 406; US-649, ADR-0264) : une ligne par
 * établissement, modifiée en place. Le secret du client n'y est jamais : seulement sa référence ({@code env:…}), que
 * la base exige ({@code ck_federation_citoyenne_reference_secret}).
 */
@Entity
@Table(name = "federation_citoyenne")
public class FederationCitoyenneJpa extends EntiteAIdentifiantAttribue<String> {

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

    /**
     * Les portées demandées, séparées par une espace; NULL si aucune au-delà de la portée minimale — jamais la chaîne
     * vide, qu'Oracle confond avec NULL.
     */
    @Column(name = "portees", length = 1024)
    private String portees;

    @Column(name = "approbation_attributs", length = 512)
    private String approbationAttributs;

    /** Les niveaux de garantie, du plus faible au plus élevé, séparés par une espace. */
    @Column(name = "niveaux_garantie", length = 1040, nullable = false)
    private String niveauxGarantie;

    @Column(name = "garantie_minimale", length = 128, nullable = false)
    private String garantieMinimale;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "modifiee_par", length = 128, nullable = false)
    private String modifieePar;

    @Column(name = "modifiee_a", nullable = false)
    private Instant modifieeA;

    protected FederationCitoyenneJpa() {
    }

    static FederationCitoyenneJpa de(IdentifiantEtablissement etablissement) {
        FederationCitoyenneJpa ligne = new FederationCitoyenneJpa();
        ligne.etablissement = etablissement.code();
        return ligne;
    }

    FederationCitoyenneJpa decrire(FederationCitoyenne federation) {
        var fournisseur = federation.fournisseur();
        libelle = fournisseur.libelle();
        emetteur = fournisseur.emetteur().toString();
        identifiantClient = fournisseur.identifiantClient();
        referenceSecret = fournisseur.secret().valeur();
        portees = fournisseur.portees().isEmpty() ? null : String.join(" ", fournisseur.portees());
        approbationAttributs = fournisseur.approbationDesAttributs();
        niveauxGarantie = federation.echelle().enTexte();
        garantieMinimale = federation.garantieMinimale();
        active = fournisseur.active();
        modifieePar = fournisseur.modifieePar();
        modifieeA = fournisseur.modifieeA();
        return this;
    }

    FederationCitoyenne versDomaine() {
        return FederationCitoyenne.declarer(new FederationCitoyenne.Declaration(
                        new IdentifiantEtablissement(etablissement), libelle, URI.create(emetteur), identifiantClient,
                        new ReferenceDeSecret(referenceSecret),
                        portees == null ? List.of() : Arrays.asList(portees.split(" ")), approbationAttributs, active),
                EchelleDeGarantie.lue(niveauxGarantie), garantieMinimale, modifieePar, modifieeA);
    }

    @Override
    public String getId() {
        return etablissement;
    }
}
