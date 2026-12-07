package ca.vinaitsolution.telesoin.domain.intervention;

import ca.vinaitsolution.telesoin.domain.exercice.MotifDeCorrection;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Note documentant une intervention clinique réalisée auprès d'un usager.
 *
 * <p>Décision d'architecture AD-24 : une note est un <strong>fait en écriture seule</strong>. Elle
 * ne se modifie pas et ne s'efface pas. Une erreur se corrige en ajoutant une note rectificative qui
 * désigne la précédente — comme au dossier papier, et pour la même raison : effacer une note
 * clinique détruit la trace de ce qui était su au moment de la décision, ce qui est précisément ce
 * qu'une révision d'incident cherche à reconstituer.
 *
 * <p>Une rectification dit <strong>pourquoi</strong> elle corrige (Devis 4.6 et 4.7) : sans motif,
 * personne ne distingue une faute de frappe d'un fait clinique révisé, et c'est précisément la
 * question que pose la relecture d'un dossier. Les rectifications consignées avant que le motif ne
 * soit exigé n'en ont pas, et n'en reçoivent pas après coup : le composant reste absent, et l'écran
 * le dit plutôt que d'inventer une raison.
 *
 * <p>La durée est saisie parce que la section 12 de l'avis demande de mesurer la charge réelle du
 * télésuivi. Elle est plafonnée à huit heures : au-delà, il s'agit d'une saisie erronée, et laisser
 * passer une note de 400 heures fausserait toute moyenne d'activité sans que personne ne le voie.
 *
 * <p>Le <strong>service</strong> au titre duquel l'intervention a été faite est facultatif (critère 3.6,
 * ADR-0042) : c'est lui que le filtre « service » de la chronologie retient. Les notes consignées avant
 * qu'il ne se saisisse n'en ont pas et n'en reçoivent pas après coup; une rectification garde celui de la
 * note qu'elle corrige, puisqu'elle documente la même intervention.
 */
public record NoteIntervention(UUID identifiant, IdentifiantUsager usager,
                               IdentifiantEtablissement etablissement, IdentifiantValeur type,
                               String resume, Duration duree, UUID alerteLiee,
                               UUID noteRectifiee, String motifRectification, String auteur,
                               Instant realiseeA, Instant consigneeA, IdentifiantValeur serviceOffert) {

    /**
     * Dérive tolérée entre l'horloge de l'appareil, qui date la réalisation, et celle du serveur, qui date la
     * consignation : une note synchronisée aussitôt depuis un téléphone en avance de quelques secondes paraissait
     * « réalisée après avoir été consignée » et partait en réconciliation (constat sur l'API OVH, 2026-12-07). La même
     * dérive que pour la date d'une saisie de terrain (OperationDeTerrain); au-delà, l'incohérence reste refusée.
     */
    public static final Duration DERIVE_D_HORLOGE_TOLEREE = Duration.ofMinutes(5);

    /** Une note sans service : celles d'avant le critère 3.6, et celles dont l'intervenant ne l'a pas précisé. */
    public NoteIntervention(UUID identifiant, IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                            IdentifiantValeur type, String resume, Duration duree, UUID alerteLiee,
                            UUID noteRectifiee, String motifRectification, String auteur, Instant realiseeA,
                            Instant consigneeA) {
        this(identifiant, usager, etablissement, type, resume, duree, alerteLiee, noteRectifiee, motifRectification,
                auteur, realiseeA, consigneeA, null);
    }

    /**
     * Référentiel des types d'intervention (DYN-03) : la note référence une valeur par son
     * identifiant, que l'établissement peut renommer ou désactiver sans altérer la note.
     */
    public static final String REFERENTIEL_DU_TYPE = "type-d-intervention";

    /** Référentiel des services offerts par l'établissement, celui des demandes et des interventions planifiées. */
    public static final String REFERENTIEL_DU_SERVICE = "service-offert";

    private static final int RESUME_MAXIMAL = 4_000;
    private static final int MOTIF_MAXIMAL = 512;
    private static final Duration DUREE_MAXIMALE = Duration.ofHours(8);

    public NoteIntervention {
        if (usager == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.intervention.note-porte-toujours-son-usager-son-etablissement",
                    "Une note porte toujours son usager et son établissement.");
        }
        if (type == null) {
            throw new RegleMetierViolee("refus.domaine.intervention.type-intervention-obligatoire",
                    "Le type d'intervention est obligatoire.");
        }
        if (resume == null || resume.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.intervention.note-sans-resume-documente-rien",
                    "Une note sans résumé ne documente rien.");
        }
        if (resume.length() > RESUME_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.intervention.resume-peut-depasser-caracteres",
                    "Le résumé ne peut pas dépasser {{resumeMaximal}} caractères.",
                    ParametreDeRefus.texte("resumeMaximal", String.valueOf(RESUME_MAXIMAL)));
        }
        if (duree == null || duree.isNegative() || duree.isZero()) {
            throw new RegleMetierViolee("refus.domaine.intervention.duree-intervention-doit-etre-positive",
                    "La durée de l'intervention doit être positive.");
        }
        if (duree.compareTo(DUREE_MAXIMALE) > 0) {
            throw new RegleMetierViolee(
                    "refus.domaine.intervention.intervention-plus-huit-heures-releve-erreur", "Une intervention de plus de huit heures relève d'une erreur de saisie.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.intervention.note-clinique-toujours-imputable-son-auteur",
                    "Une note clinique est toujours imputable à son auteur.");
        }
        if (realiseeA == null || consigneeA == null) {
            throw new RegleMetierViolee("refus.domaine.intervention.horodatages-realisation-consignation-requis",
                    "Les horodatages de réalisation et de consignation sont requis.");
        }
        if (realiseeA.isAfter(consigneeA.plus(DERIVE_D_HORLOGE_TOLEREE))) {
            throw new RegleMetierViolee(
                    "refus.domaine.intervention.intervention-peut-avoir-ete-realisee-apres-avoir", "Une intervention ne peut pas avoir été réalisée après avoir été consignée.");
        }
        resume = resume.trim();
        motifRectification = motifCoherent(noteRectifiee, motifRectification);
    }

    private static String motifCoherent(UUID noteRectifiee, String saisi) {
        String motif = saisi == null || saisi.isBlank() ? null : saisi.strip();
        if (motif != null && noteRectifiee == null) {
            throw new RegleMetierViolee("refus.domaine.intervention.seule-rectification-porte-motif-rectification",
                    "Seule une rectification porte un motif de rectification.");
        }
        if (motif != null && motif.length() > MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.intervention.motif-rectification-tient-caracteres",
                    "Le motif de rectification tient en {{motifMaximal}} caractères.",
                    ParametreDeRefus.texte("motifMaximal", String.valueOf(MOTIF_MAXIMAL)));
        }
        return motif;
    }

    public static NoteIntervention consigner(IdentifiantUsager usager,
                                             IdentifiantEtablissement etablissement,
                                             IdentifiantValeur type, String resume, Duration duree,
                                             UUID alerteLiee, String auteur, Instant realiseeA,
                                             Instant maintenant) {
        return new NoteIntervention(UUID.randomUUID(), usager, etablissement, type, resume, duree,
                alerteLiee, null, null, auteur, realiseeA == null ? maintenant : realiseeA, maintenant);
    }

    /**
     * Note rectificative : elle s'ajoute et désigne celle qu'elle corrige, laquelle demeure lisible
     * et inchangée. Le motif est celui que la règle du type a admis (Devis 4.7, ADR-0039) : exigé par
     * défaut, facultatif si l'établissement l'a décidé pour ce type.
     */
    public NoteIntervention rectifier(String nouveauResume, MotifDeCorrection motif, String auteurRectification,
                                      Instant maintenant) {
        if (motif == null) {
            throw new RegleMetierViolee(
                    "refus.domaine.intervention.rectification-passe-regle-son-type-dit-si-motif", "Une rectification passe par la règle de son type, qui dit si le motif est requis.");
        }
        return new NoteIntervention(UUID.randomUUID(), usager, etablissement, type, nouveauResume,
                duree, alerteLiee, identifiant, motif.texte().orElse(null), auteurRectification, realiseeA,
                maintenant, serviceOffert);
    }

    /**
     * La même note, rattachée au service au titre duquel l'intervention a été faite (critère 3.6). Seule une
     * note originale le reçoit : une rectification reprend celui de la note qu'elle corrige.
     */
    public NoteIntervention auService(IdentifiantValeur service) {
        if (estRectification()) {
            throw new RegleMetierViolee("refus.domaine.intervention.rectification-garde-service-note-corrige",
                    "Une rectification garde le service de la note qu'elle corrige.");
        }
        return new NoteIntervention(identifiant, usager, etablissement, type, resume, duree, alerteLiee,
                noteRectifiee, motifRectification, auteur, realiseeA, consigneeA, service);
    }

    /**
     * Addenda : un complément rattaché à cette note, qui ne la corrige pas et ne la masque pas
     * (Devis 4.6). La note reste telle quelle, non rectifiée; l'addenda se lit avec elle.
     */
    public AddendaDeNote completer(String texte, String auteurAddenda, Instant maintenant) {
        if (maintenant == null || maintenant.isBefore(consigneeA)) {
            throw new RegleMetierViolee("refus.domaine.intervention.addenda-suit-note-complete",
                    "Un addenda suit la note qu'il complète.");
        }
        return new AddendaDeNote(UUID.randomUUID(), identifiant, usager, etablissement, texte, auteurAddenda,
                maintenant);
    }

    /** Le temps écoulé entre l'intervention et sa consignation. */
    public Duration delaiDeConsignation() {
        return Duration.between(realiseeA, consigneeA);
    }

    /**
     * Note tardive : consignée plus de {@code seuil} après l'intervention (Devis 4.6). Le seuil est un
     * paramètre de l'établissement; une rectification n'est jamais tardive — elle reprend l'instant de
     * l'intervention qu'elle corrige, et son retard dirait seulement quand l'erreur a été vue.
     */
    public boolean estTardive(Duration seuil) {
        return !estRectification() && delaiDeConsignation().compareTo(seuil) > 0;
    }

    public boolean estRectification() {
        return noteRectifiee != null;
    }

    public Optional<UUID> alerte() {
        return Optional.ofNullable(alerteLiee);
    }

    /** Le service au titre duquel l'intervention a été faite, s'il a été précisé (critère 3.6). */
    public Optional<IdentifiantValeur> service() {
        return Optional.ofNullable(serviceOffert);
    }
}
