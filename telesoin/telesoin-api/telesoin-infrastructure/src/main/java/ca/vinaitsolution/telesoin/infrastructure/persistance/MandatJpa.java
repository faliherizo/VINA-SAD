package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Un mandat confié à un partenaire (critères 8.2 à 8.5; ADR-0047, Liquibase 092). Il reçoit sa fin une fois, par une
 * mise à jour conditionnelle ({@link MandatsRepository#terminer}); sur PostgreSQL, la base refuse toute autre
 * réécriture.
 */
@Entity
@Table(name = "mandat_partenaire")
public class MandatJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "partenaire_id", nullable = false, updatable = false)
    private UUID partenaire;

    @Column(name = "entente_id", nullable = false, updatable = false)
    private UUID entente;

    @Column(name = "orientation_id", nullable = false, updatable = false)
    private UUID orientation;

    @Column(name = "demande_id", nullable = false, updatable = false)
    private UUID demande;

    @Column(name = "usager_id", nullable = false, updatable = false)
    private UUID usager;

    @Column(name = "equipe_id", nullable = false, updatable = false)
    private UUID equipe;

    @Column(name = "service_valeur_id", nullable = false, updatable = false)
    private UUID service;

    @Column(name = "accepte_par", length = 128, nullable = false, updatable = false)
    private String acceptePar;

    @Column(name = "confie_le", nullable = false, updatable = false)
    private Instant confieLe;

    @Column(name = "termine_par", length = 128)
    private String terminePar;

    @Column(name = "termine_le")
    private Instant termineLe;

    @Column(name = "motif_fin", length = 500)
    private String motifFin;

    protected MandatJpa() {
    }

    /** Le mandat tel qu'il est confié : sans fin. */
    static MandatJpa de(Mandat mandat) {
        MandatJpa ligne = new MandatJpa();
        ligne.identifiant = mandat.identifiant();
        ligne.etablissement = mandat.etablissement().code();
        ligne.partenaire = mandat.partenaire();
        ligne.entente = mandat.entente();
        ligne.orientation = mandat.orientation();
        ligne.demande = mandat.demande();
        ligne.usager = mandat.usager().valeur();
        ligne.equipe = mandat.equipe().valeur();
        ligne.service = mandat.service().valeur();
        ligne.acceptePar = mandat.acceptePar();
        ligne.confieLe = mandat.confieLe();
        return ligne;
    }

    Mandat versDomaine() {
        return new Mandat(identifiant, new IdentifiantEtablissement(etablissement), partenaire, entente, orientation,
                demande, new IdentifiantUsager(usager), new IdentifiantEquipe(equipe), new IdentifiantValeur(service),
                acceptePar, confieLe, terminePar == null ? Optional.empty()
                : Optional.of(new Mandat.Fin(terminePar, termineLe, motifFin)));
    }

    String etablissement() {
        return etablissement;
    }

    UUID usager() {
        return usager;
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
