package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une déclaration de consentement pour une finalité (Liquibase 075; ADR-0028), en ajout seul. La base n'admet qu'une
 * déclaration par rang, pour un usager et une finalité.
 */
@Entity
@Immutable
@Table(name = "consentement_finalite")
public class DeclarationDeConsentementJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "finalite_valeur_id", nullable = false)
    private UUID finalite;

    @Column(name = "rang", nullable = false)
    private int rang;

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", length = 16, nullable = false)
    private DeclarationDeConsentement.Nature nature;

    @Column(name = "survenue_a", nullable = false)
    private Instant survenueA;

    @Column(name = "recueilli_par", length = 128, nullable = false)
    private String recueilliPar;

    @Column(name = "moyen_valeur_id", nullable = false)
    private UUID moyen;

    @Column(name = "version_du_texte", length = 64)
    private String versionDuTexte;

    @Column(name = "motif", length = 512)
    private String motif;

    protected DeclarationDeConsentementJpa() {
    }

    static DeclarationDeConsentementJpa de(DeclarationDeConsentement declaration) {
        DeclarationDeConsentement.Preuve preuve = declaration.preuve();
        DeclarationDeConsentementJpa ligne = new DeclarationDeConsentementJpa();
        ligne.identifiant = declaration.identifiant();
        ligne.etablissement = declaration.etablissement().code();
        ligne.usagerId = declaration.usager().valeur();
        ligne.finalite = declaration.finalite().valeur();
        ligne.rang = declaration.rang();
        ligne.nature = declaration.nature();
        ligne.survenueA = preuve.survenueA();
        ligne.recueilliPar = preuve.recueilliPar();
        ligne.moyen = preuve.moyen().valeur();
        ligne.versionDuTexte = preuve.versionDuTexte();
        ligne.motif = preuve.motif();
        return ligne;
    }

    DeclarationDeConsentement versDomaine() {
        return new DeclarationDeConsentement(identifiant, new IdentifiantEtablissement(etablissement),
                new IdentifiantUsager(usagerId), new IdentifiantValeur(finalite), rang, nature,
                new DeclarationDeConsentement.Preuve(survenueA, recueilliPar, new IdentifiantValeur(moyen),
                        versionDuTexte, motif));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
