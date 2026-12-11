package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.demande.ChangementDePriorite;
import ca.vinaitsolution.telesoin.domain.demande.InscriptionEnListeDAttente;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une ligne de l'historique des priorités d'une inscription en liste d'attente (critère 2.5), en ajout seul : la base
 * refuse toute réécriture hors destruction sur instruction.
 */
@Entity
@Immutable
@Table(name = "liste_attente_priorite")
public class ChangementDePrioriteJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "inscription_id", nullable = false)
    private UUID inscriptionId;

    @Column(name = "rang", nullable = false)
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "avant_valeur_id")
    private UUID avantValeurId;

    @Column(name = "apres_valeur_id", nullable = false)
    private UUID apresValeurId;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "survenu_a", nullable = false)
    private Instant survenuA;

    @Column(name = "motif", length = 512)
    private String motif;

    protected ChangementDePrioriteJpa() {
    }

    /** La ligne du changement, au rang donné dans l'historique de l'inscription. */
    static ChangementDePrioriteJpa de(InscriptionEnListeDAttente inscription, ChangementDePriorite changement,
                                      int rang) {
        ChangementDePrioriteJpa ligne = new ChangementDePrioriteJpa();
        ligne.identifiant = changement.identifiant();
        ligne.inscriptionId = inscription.identifiant();
        ligne.rang = rang;
        ligne.etablissement = inscription.fiche().etablissement().code();
        ligne.usagerId = inscription.fiche().usager().valeur();
        ligne.avantValeurId = Optional.ofNullable(changement.avant()).map(IdentifiantValeur::valeur).orElse(null);
        ligne.apresValeurId = changement.apres().valeur();
        ligne.auteur = changement.auteur();
        ligne.survenuA = changement.survenuA();
        ligne.motif = changement.motif();
        return ligne;
    }

    ChangementDePriorite versDomaine() {
        return new ChangementDePriorite(identifiant,
                Optional.ofNullable(avantValeurId).map(IdentifiantValeur::new).orElse(null),
                new IdentifiantValeur(apresValeurId), auteur, survenuA, motif);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
