package ca.vinaitsolution.telesoin.domain.demande;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Inscription d'une demande sur la liste d'attente de son service (critère 2.5 du Devis, ADR-0029).
 *
 * <p>La liste d'attente n'est pas une table à part que l'on tiendrait à la main : c'est l'ensemble des
 * inscriptions actives d'un service, rangées par priorité puis par date d'inscription. Une inscription
 * naît d'une demande — dont elle reprend l'usager, le service, l'équipe et la priorité —, change de
 * priorité avec un motif, chaque changement conservé en ajout seul, et sort de la liste une fois, avec
 * un motif (prise en charge, refus, décès, déménagement…).
 */
public final class InscriptionEnListeDAttente {

    private final UUID identifiant;
    private final UUID demande;
    private final IdentifiantEtablissement etablissement;
    private final IdentifiantUsager usager;
    private final IdentifiantValeur service;
    private final IdentifiantEquipe equipe;
    private final Instant inscriteA;
    private final String inscritePar;

    private IdentifiantValeur priorite;
    private Sortie sortie;
    private final List<ChangementDePriorite> nouveauxChangements = new ArrayList<>();

    /** Ce qu'une inscription retient, relu tel quel de la persistance. */
    public record Fiche(UUID identifiant, UUID demande, IdentifiantEtablissement etablissement,
                        IdentifiantUsager usager, IdentifiantValeur service, IdentifiantEquipe equipe,
                        Instant inscriteA, String inscritePar) {

        public Fiche {
            Objects.requireNonNull(identifiant, "identifiant");
            Objects.requireNonNull(demande, "demande");
            Objects.requireNonNull(inscriteA, "inscriteA");
            if (etablissement == null || usager == null || service == null || equipe == null) {
                throw new RegleMetierViolee("refus.domaine.demande.inscription-nomme-son-usager-son-service-son",
                        "Une inscription nomme son usager, son service et son équipe.");
            }
            if (inscritePar == null || inscritePar.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.demande.inscription-liste-attente-imputable",
                        "Une inscription en liste d'attente est imputable.");
            }
        }
    }

    /** La sortie unique de la liste : qui, quand, pourquoi. */
    public record Sortie(String par, Instant le, String motif) {

        public Sortie {
            if (par == null || par.isBlank() || le == null || motif == null || motif.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.demande.sortie-liste-attente-dit-decidee-quand-pourquoi",
                        "La sortie d'une liste d'attente dit qui l'a décidée, quand et pourquoi.");
            }
            motif = motif.strip();
            if (motif.length() > EvenementDeDemande.MOTIF_MAXIMAL) {
                throw new RegleMetierViolee("refus.domaine.demande.motif-tient-caracteres",
                        "Un motif tient en {{motifMaximal}} caractères.",
                        ParametreDeRefus.texte("motifMaximal", String.valueOf(EvenementDeDemande.MOTIF_MAXIMAL)));
            }
        }
    }

    private InscriptionEnListeDAttente(Fiche fiche) {
        this.identifiant = fiche.identifiant();
        this.demande = fiche.demande();
        this.etablissement = fiche.etablissement();
        this.usager = fiche.usager();
        this.service = fiche.service();
        this.equipe = fiche.equipe();
        this.inscriteA = fiche.inscriteA();
        this.inscritePar = fiche.inscritePar();
    }

    /**
     * Inscrit une demande ouverte sur la liste de son service, à sa priorité du moment. La première
     * ligne de l'historique des priorités est celle de l'inscription, sans priorité antérieure.
     */
    public static InscriptionEnListeDAttente inscrire(UUID identifiant, DemandeDeService laDemande, UUID ligne,
                                                      String auteur, Instant maintenant) {
        if (laDemande.nature().estClose()) {
            throw new RegleMetierViolee("refus.domaine.demande.demande-close-inscrit-liste-attente",
                    "Une demande close ne s'inscrit pas en liste d'attente.");
        }
        InscriptionEnListeDAttente inscription = new InscriptionEnListeDAttente(new Fiche(identifiant,
                laDemande.identifiant(), laDemande.etablissement(), laDemande.usager(),
                laDemande.rattachements().service(), laDemande.equipe(), maintenant, auteur));
        inscription.priorite = laDemande.priorite();
        inscription.nouveauxChangements.add(new ChangementDePriorite(ligne, null, laDemande.priorite(), auteur,
                maintenant, null));
        return inscription;
    }

    public static InscriptionEnListeDAttente reconstituer(Fiche fiche, IdentifiantValeur priorite, Sortie sortie) {
        InscriptionEnListeDAttente inscription = new InscriptionEnListeDAttente(fiche);
        inscription.priorite = Objects.requireNonNull(priorite, "priorite");
        inscription.sortie = sortie;
        return inscription;
    }

    /** Change la priorité de l'inscription, avec son motif; le changement s'ajoute à l'historique. */
    public void changerDePriorite(IdentifiantValeur nouvelle, String motif, ChangementDePriorite.Auteur auteur) {
        exigerInscrite();
        if (Objects.equals(nouvelle, priorite)) {
            throw new RegleMetierViolee("refus.domaine.demande.inscription-deja-priorite",
                    "L'inscription a déjà cette priorité.");
        }
        if (motif == null || motif.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.demande.changement-priorite-liste-attente-exige-motif",
                    "Un changement de priorité en liste d'attente exige un motif.");
        }
        ChangementDePriorite changement = new ChangementDePriorite(auteur.ligne(), priorite, nouvelle, auteur.par(),
                auteur.le(), motif);
        priorite = nouvelle;
        nouveauxChangements.add(changement);
    }

    /** Sort l'inscription de la liste, une fois. */
    public void sortir(Sortie laSortie) {
        exigerInscrite();
        sortie = Objects.requireNonNull(laSortie, "sortie");
    }

    /** Le temps passé en liste : jusqu'à la sortie, ou jusqu'à maintenant si elle y est encore. */
    public Duration delaiDAttente(Instant maintenant) {
        Instant fin = sortie == null ? maintenant : sortie.le();
        return fin.isBefore(inscriteA) ? Duration.ZERO : Duration.between(inscriteA, fin);
    }

    public boolean estActive() {
        return sortie == null;
    }

    private void exigerInscrite() {
        if (sortie != null) {
            throw new RegleMetierViolee("refus.domaine.demande.inscription-deja-sortie-liste-attente",
                    "Cette inscription est déjà sortie de la liste d'attente.");
        }
    }

    /** Les changements de priorité produits depuis l'inscription ou la relecture, à ajouter dans l'ordre. */
    public List<ChangementDePriorite> nouveauxChangements() {
        return List.copyOf(nouveauxChangements);
    }

    public Fiche fiche() {
        return new Fiche(identifiant, demande, etablissement, usager, service, equipe, inscriteA, inscritePar);
    }

    public UUID identifiant() {
        return identifiant;
    }

    public IdentifiantValeur priorite() {
        return priorite;
    }

    public Optional<Sortie> sortie() {
        return Optional.ofNullable(sortie);
    }
}
