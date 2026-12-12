package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.intervention.BrouillonDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritUtilise;
import ca.vinaitsolution.telesoin.domain.intervention.StatutDeBrouillon;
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

/**
 * Un brouillon de note d'intervention (critère 4.5, Liquibase 100, 101 et 258; ADR-0057). Il se réécrit tant qu'il est
 * en cours, par une seule instruction conditionnelle ({@link BrouillonsDeNotesRepository#reecrire}); clos, la base
 * le fige.
 */
@Entity
@Table(name = "note_brouillon")
public class BrouillonDeNoteJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "gabarit", length = 64)
    private String gabarit;

    @Column(name = "gabarit_version")
    private Integer gabaritVersion;

    @Column(name = "ouvert_a", nullable = false)
    private Instant ouvertA;

    @Column(name = "modifie_a", nullable = false)
    private Instant modifieA;

    @Column(name = "type_valeur_id")
    private UUID typeValeurId;

    @Column(name = "service_valeur_id")
    private UUID serviceValeurId;

    @Column(name = "texte", length = 4000, nullable = false)
    private String texte;

    @Column(name = "duree_minutes")
    private Integer dureeMinutes;

    @Column(name = "realisee_a")
    private Instant realiseeA;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", length = 16, nullable = false)
    private StatutDeBrouillon statut;

    @Column(name = "note_id")
    private UUID noteId;

    @Column(name = "clos_a")
    private Instant closA;

    protected BrouillonDeNoteJpa() {
    }

    static BrouillonDeNoteJpa de(BrouillonDeNote brouillon) {
        BrouillonDeNote.Contenu contenu = brouillon.contenu();
        BrouillonDeNoteJpa ligne = new BrouillonDeNoteJpa();
        ligne.identifiant = brouillon.identifiant();
        ligne.etablissement = brouillon.etablissement().code();
        ligne.usagerId = brouillon.usager().valeur();
        ligne.auteur = brouillon.auteur();
        ligne.gabarit = brouillon.gabarit().map(GabaritUtilise::code).orElse(null);
        ligne.gabaritVersion = brouillon.gabarit().map(GabaritUtilise::version).orElse(null);
        ligne.ouvertA = brouillon.ouvertA();
        ligne.modifieA = brouillon.modifieA();
        ligne.typeValeurId = valeur(contenu.type());
        ligne.serviceValeurId = valeur(contenu.service());
        ligne.texte = contenu.texte();
        ligne.dureeMinutes = contenu.dureeMinutes();
        ligne.realiseeA = contenu.realiseeA();
        ligne.statut = brouillon.statut();
        ligne.noteId = brouillon.note().orElse(null);
        ligne.closA = brouillon.closA().orElse(null);
        return ligne;
    }

    /** Ce que la réécriture d'un brouillon en cours change : son contenu et, s'il se clôt, sa clôture. */
    BrouillonsDeNotesRepository.Reecriture reecriture() {
        return new BrouillonsDeNotesRepository.Reecriture(identifiant, etablissement, modifieA, typeValeurId,
                serviceValeurId, texte, dureeMinutes, realiseeA, statut, noteId, closA);
    }

    BrouillonDeNote versDomaine() {
        return BrouillonDeNote.reconstituer(new BrouillonDeNote.Etat(identifiant,
                new IdentifiantEtablissement(etablissement), new IdentifiantUsager(usagerId), auteur,
                gabarit == null ? null : new GabaritUtilise(gabarit, gabaritVersion), ouvertA, modifieA,
                new BrouillonDeNote.Contenu(identifiantValeur(typeValeurId), texte, dureeMinutes, realiseeA,
                        identifiantValeur(serviceValeurId)), statut, noteId, closA));
    }

    private static UUID valeur(IdentifiantValeur valeur) {
        return valeur == null ? null : valeur.valeur();
    }

    private static IdentifiantValeur identifiantValeur(UUID valeur) {
        return valeur == null ? null : new IdentifiantValeur(valeur);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
