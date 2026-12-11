package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.EvenementDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.NatureDeDemande;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une ligne de l'historique d'une demande (critères 2.2 et 2.3, Liquibase 076), en ajout seul : la base refuse toute
 * réécriture hors destruction sur instruction. Son rang ordonne l'historique de la demande.
 */
@Entity
@Immutable
@Table(name = "demande_evenement")
public class EvenementDeDemandeJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "demande_id", nullable = false)
    private UUID demandeId;

    @Column(name = "rang", nullable = false)
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "nature", length = 24, nullable = false)
    private String nature;

    @Column(name = "etat", length = 40, nullable = false)
    private String etat;

    @Column(name = "nature_etat", length = 16, nullable = false)
    private String natureEtat;

    @Column(name = "transition", length = 40)
    private String transition;

    @Column(name = "version_du_cycle", nullable = false)
    private int versionDuCycle;

    @Column(name = "avant", length = 1000)
    private String avant;

    @Column(name = "apres", length = 1000)
    private String apres;

    @Column(name = "motif", length = 512)
    private String motif;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "survenue_a", nullable = false)
    private Instant survenueA;

    @Column(name = "consigne_a", nullable = false)
    private Instant consigneA;

    protected EvenementDeDemandeJpa() {
    }

    /** La ligne de cet événement, au rang donné dans l'historique de la demande. */
    static EvenementDeDemandeJpa de(DemandeDeService demande, EvenementDeDemande evenement, int rang) {
        EvenementDeDemandeJpa ligne = new EvenementDeDemandeJpa();
        ligne.identifiant = evenement.identifiant();
        ligne.demandeId = demande.identifiant();
        ligne.rang = rang;
        ligne.etablissement = demande.etablissement().code();
        ligne.usagerId = demande.usager().valeur();
        ligne.nature = evenement.nature().name();
        ligne.etat = evenement.etat();
        ligne.natureEtat = evenement.natureEtat().name();
        ligne.transition = evenement.transition();
        ligne.versionDuCycle = evenement.versionDuCycle();
        ligne.avant = evenement.changement().avant();
        ligne.apres = evenement.changement().apres();
        ligne.motif = evenement.motif();
        ligne.auteur = evenement.imputation().auteur();
        ligne.survenueA = evenement.imputation().survenueA();
        ligne.consigneA = evenement.imputation().consigneA();
        return ligne;
    }

    EvenementDeDemande versDomaine() {
        return new EvenementDeDemande(identifiant, EvenementDeDemande.Nature.valueOf(nature), etat,
                NatureDeDemande.valueOf(natureEtat), transition, versionDuCycle,
                new EvenementDeDemande.Changement(avant, apres), motif,
                new EvenementDeDemande.Imputation(auteur, survenueA, consigneA));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
