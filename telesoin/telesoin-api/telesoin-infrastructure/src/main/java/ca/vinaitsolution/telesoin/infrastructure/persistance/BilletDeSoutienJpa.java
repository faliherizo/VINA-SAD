package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.CategorieDeDemande;
import ca.vinaitsolution.telesoin.domain.billetterie.EvenementDuBillet;
import ca.vinaitsolution.telesoin.domain.billetterie.Geste;
import ca.vinaitsolution.telesoin.domain.billetterie.NumeroDeReference;
import ca.vinaitsolution.telesoin.domain.billetterie.OccurrenceDIncident;
import ca.vinaitsolution.telesoin.domain.billetterie.Ouverture;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.SaisieDeLaDemande;
import ca.vinaitsolution.telesoin.domain.incident.EmpreinteDAlerte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une demande de soutien (Liquibase 145, ADR-0105), en ajout seul : son état se lit dans son historique
 * ({@link EvenementDeBilletJpa}). Une demande de la supervision n'a pas d'établissement et porte l'occurrence de
 * l'alerte qui l'a ouverte.
 */
@Entity
@Immutable
@Table(name = "billet_de_soutien")
public class BilletDeSoutienJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "numero", length = 16, nullable = false)
    private String numero;

    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Column(name = "categorie", length = 16, nullable = false)
    private String categorie;

    @Column(name = "objet", length = 200, nullable = false)
    private String objet;

    @Column(name = "description", length = 4000, nullable = false)
    private String description;

    @Column(name = "gravite_declaree", length = 2, nullable = false)
    private String graviteDeclaree;

    @Column(name = "ouvert_a", nullable = false)
    private Instant ouvertA;

    @Column(name = "incident_empreinte", length = 64)
    private String incidentEmpreinte;

    @Column(name = "incident_debut_a")
    private Instant incidentDebutA;

    @Column(name = "incident_alerte", length = 128)
    private String incidentAlerte;

    @Column(name = "incident_resume", length = 1000)
    private String incidentResume;

    protected BilletDeSoutienJpa() {
    }

    static BilletDeSoutienJpa de(BilletDeSoutien billet) {
        BilletDeSoutienJpa ligne = new BilletDeSoutienJpa();
        SaisieDeLaDemande saisie = billet.saisie();
        Optional<OccurrenceDIncident> incident = billet.incident();
        ligne.identifiant = billet.identifiant();
        ligne.numero = billet.numero().valeur();
        ligne.etablissement = billet.etablissement().map(IdentifiantEtablissement::code).orElse(null);
        ligne.categorie = saisie.categorie().name();
        ligne.objet = saisie.objet();
        ligne.description = saisie.description();
        ligne.graviteDeclaree = saisie.graviteDeclaree().name();
        ligne.ouvertA = billet.ouvertA();
        ligne.incidentEmpreinte = incident.map(occurrence -> occurrence.empreinte().valeur()).orElse(null);
        ligne.incidentDebutA = incident.map(OccurrenceDIncident::debutA).orElse(null);
        ligne.incidentAlerte = incident.map(OccurrenceDIncident::alerte).orElse(null);
        ligne.incidentResume = incident.map(OccurrenceDIncident::resume).orElse(null);
        return ligne;
    }

    /** La demande, avec son historique dans l'ordre des rangs : le premier fait est son ouverture. */
    BilletDeSoutien versDomaine(List<EvenementDuBillet> faits) {
        EvenementDuBillet ouverture = faits.getFirst();
        return new BilletDeSoutien(new Ouverture(identifiant, new NumeroDeReference(numero),
                new Geste(ouverture.identifiant(), ouverture.auteur(), ouverture.survenuA())),
                Optional.ofNullable(etablissement).map(IdentifiantEtablissement::new),
                new SaisieDeLaDemande(CategorieDeDemande.valueOf(categorie), objet, description,
                        PrioriteDeSoutien.valueOf(graviteDeclaree)),
                Optional.ofNullable(incidentEmpreinte).map(empreinte -> new OccurrenceDIncident(
                        new EmpreinteDAlerte(empreinte), incidentDebutA, incidentAlerte, incidentResume)),
                faits);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
