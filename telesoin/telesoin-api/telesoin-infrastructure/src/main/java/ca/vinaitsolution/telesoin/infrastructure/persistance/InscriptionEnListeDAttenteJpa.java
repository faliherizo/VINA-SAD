package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.demande.InscriptionEnListeDAttente;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Inscription d'une demande sur la liste d'attente de son service (critère 2.5, Liquibase 076). Seules la priorité
 * courante et la sortie changent; l'historique des priorités est dans {@link ChangementDePrioriteJpa}.
 */
@Entity
@Table(name = "liste_attente_inscription")
public class InscriptionEnListeDAttenteJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "demande_id", nullable = false, updatable = false)
    private UUID demandeId;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false, updatable = false)
    private UUID usagerId;

    @Column(name = "service_valeur_id", nullable = false, updatable = false)
    private UUID serviceValeurId;

    @Column(name = "equipe_id", nullable = false, updatable = false)
    private UUID equipeId;

    @Column(name = "priorite_valeur_id", nullable = false)
    private UUID prioriteValeurId;

    @Column(name = "inscrite_a", nullable = false, updatable = false)
    private Instant inscriteA;

    @Column(name = "inscrite_par", length = 128, nullable = false, updatable = false)
    private String inscritePar;

    @Column(name = "sortie_a")
    private Instant sortieA;

    @Column(name = "sortie_par", length = 128)
    private String sortiePar;

    @Column(name = "motif_sortie", length = 512)
    private String motifSortie;

    protected InscriptionEnListeDAttenteJpa() {
    }

    /** La ligne d'une inscription neuve. */
    static InscriptionEnListeDAttenteJpa de(InscriptionEnListeDAttente inscription) {
        InscriptionEnListeDAttente.Fiche fiche = inscription.fiche();
        InscriptionEnListeDAttenteJpa ligne = new InscriptionEnListeDAttenteJpa();
        ligne.identifiant = fiche.identifiant();
        ligne.demandeId = fiche.demande();
        ligne.etablissement = fiche.etablissement().code();
        ligne.usagerId = fiche.usager().valeur();
        ligne.serviceValeurId = fiche.service().valeur();
        ligne.equipeId = fiche.equipe().valeur();
        ligne.inscriteA = fiche.inscriteA();
        ligne.inscritePar = fiche.inscritePar();
        ligne.actualiser(inscription);
        return ligne;
    }

    /** Reporte la priorité courante et la sortie de l'inscription; la fiche, elle, ne change jamais. */
    void actualiser(InscriptionEnListeDAttente inscription) {
        prioriteValeurId = inscription.priorite().valeur();
        sortieA = inscription.sortie().map(InscriptionEnListeDAttente.Sortie::le).orElse(null);
        sortiePar = inscription.sortie().map(InscriptionEnListeDAttente.Sortie::par).orElse(null);
        motifSortie = inscription.sortie().map(InscriptionEnListeDAttente.Sortie::motif).orElse(null);
    }

    InscriptionEnListeDAttente versDomaine() {
        return InscriptionEnListeDAttente.reconstituer(new InscriptionEnListeDAttente.Fiche(identifiant, demandeId,
                        new IdentifiantEtablissement(etablissement), new IdentifiantUsager(usagerId),
                        new IdentifiantValeur(serviceValeurId), new IdentifiantEquipe(equipeId), inscriteA, inscritePar),
                new IdentifiantValeur(prioriteValeurId),
                sortieA == null ? null : new InscriptionEnListeDAttente.Sortie(sortiePar, sortieA, motifSortie));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
