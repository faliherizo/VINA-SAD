package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.EvenementDuBillet;
import ca.vinaitsolution.telesoin.domain.billetterie.NatureDeLEvenement;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un fait de l'historique d'une demande de soutien (Liquibase 145, ADR-0105), en ajout seul, à son rang : l'unicité
 * (demande, rang) ne laisse qu'un fait par rang.
 */
@Entity
@Immutable
@Table(name = "evenement_de_billet")
public class EvenementDeBilletJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "billet", nullable = false)
    private UUID billet;

    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Column(name = "rang", nullable = false)
    private int rang;

    @Column(name = "nature", length = 32, nullable = false)
    private String nature;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "survenu_a", nullable = false)
    private Instant survenuA;

    @Column(name = "texte", length = 4000, nullable = false)
    private String texte;

    @Column(name = "interne", nullable = false)
    private boolean interne;

    @Column(name = "priorite", length = 2)
    private String priorite;

    protected EvenementDeBilletJpa() {
    }

    /** Le fait de cette demande, au rang qu'il occupe dans son historique (à partir de 0). */
    static EvenementDeBilletJpa de(BilletDeSoutien billet, EvenementDuBillet fait, int rang) {
        EvenementDeBilletJpa ligne = new EvenementDeBilletJpa();
        ligne.identifiant = fait.identifiant();
        ligne.billet = billet.identifiant();
        ligne.etablissement = billet.etablissement().map(IdentifiantEtablissement::code).orElse(null);
        ligne.rang = rang;
        ligne.nature = fait.nature().name();
        ligne.auteur = fait.auteur();
        ligne.survenuA = fait.survenuA();
        ligne.texte = fait.texte();
        ligne.interne = fait.interne();
        ligne.priorite = fait.priorite().map(Enum::name).orElse(null);
        return ligne;
    }

    EvenementDuBillet versDomaine() {
        return new EvenementDuBillet(identifiant, NatureDeLEvenement.valueOf(nature), auteur, survenuA, texte,
                interne, Optional.ofNullable(priorite).map(PrioriteDeSoutien::valueOf));
    }

    UUID billet() {
        return billet;
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
