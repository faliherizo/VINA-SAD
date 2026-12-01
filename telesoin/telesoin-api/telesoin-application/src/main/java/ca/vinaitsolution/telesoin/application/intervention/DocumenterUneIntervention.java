package ca.vinaitsolution.telesoin.application.intervention;

import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.exercice.ChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation;
import ca.vinaitsolution.telesoin.domain.intervention.AddendaDeNote;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Documentation des interventions réalisées (section 8 et 10.1 de l'avis).
 *
 * <p>Jusqu'ici, une action clinique ne se documentait qu'en fermant une alerte. Or l'essentiel du
 * télésuivi se passe entre les alertes : appels de courtoisie, enseignement, dépannage d'appareil,
 * coordination. Sans note, cette charge est invisible — et un projet pilote qui ne mesure pas sa
 * charge réelle conclura à tort qu'elle est nulle.
 *
 * <p>Décision AD-24 : une note ne se modifie ni ne s'efface. Une correction s'ajoute et désigne la
 * note qu'elle rectifie; un complément s'y ajoute en addenda, sans la corriger (Devis 4.6).
 *
 * <p><strong>Champ d'exercice</strong> (Devis 4.1, ADR-0039). Au-delà de la permission de consigner,
 * la règle du type de note dit quels champs d'exercice peuvent le consigner, le rectifier ou le
 * compléter; la vérification a lieu ici, au serveur, quel que soit l'écran.
 *
 * <p><strong>Portée</strong> (FONC-T01). Consigner, rectifier et lire les notes d'un usager ne
 * s'exercent, à portée d'équipe, que sur les usagers dont une équipe active de la personne est
 * responsable. Les notes se lisent usager par usager : refuser l'usager entier suffit à ce que la
 * page et son total ne comptent que ce qui s'ouvre.
 */
public class DocumenterUneIntervention {

    private static final String CONSIGNER = "dossier-sante.dossier.consigner";
    private static final String CONSULTER = "dossier-sante.dossier.consulter";

    private final DepotInterventions depot;
    private final DepotEpisodesSuivi depotEpisodes;
    private final ConsulterLesReferentiels referentiels;
    private final Regles regles;
    private final PorteeDuDossier portee;
    private final Clock horloge;

    /** Les sources du cas d'utilisation, regroupées pour que le constructeur reste lisible. */
    public record Sources(DepotInterventions interventions, DepotEpisodesSuivi episodes,
                          ConsulterLesReferentiels referentiels) {
    }

    /**
     * Ce que l'établissement règle : la consignation par champ d'exercice et le motif de correction
     * par type (Devis 4.1, 4.7), le seuil de la note tardive (Devis 4.6).
     */
    public record Regles(ReglesDeConsignation consignation, SeuilDeNoteTardive seuil) {
    }

    /** Sans règle de l'établissement : aucun champ exigé, motif exigé, seuil de produit. */
    public DocumenterUneIntervention(Sources sources, PorteeDuDossier portee, Clock horloge) {
        this(sources, new Regles(ReglesDeConsignation.AUCUNE, SeuilDeNoteTardive.parDefaut()), portee, horloge);
    }

    public DocumenterUneIntervention(Sources sources, Regles regles, PorteeDuDossier portee, Clock horloge) {
        this.depot = sources.interventions();
        this.depotEpisodes = sources.episodes();
        this.referentiels = sources.referentiels();
        this.regles = regles;
        this.portee = portee;
        this.horloge = horloge;
    }

    /**
     * @param type    identifiant d'une valeur active du référentiel des types d'intervention
     * @param service identifiant d'une valeur active du référentiel des services offerts, facultatif
     *                (critère 3.6)
     */
    public record CommandeNote(IdentifiantUsager usager, UUID type, String resume,
                               int dureeMinutes, UUID alerteLiee, Instant realiseeA, UUID service) {

        /** Une note sans service précisé. */
        public CommandeNote(IdentifiantUsager usager, UUID type, String resume, int dureeMinutes, UUID alerteLiee,
                            Instant realiseeA) {
            this(usager, type, resume, dureeMinutes, alerteLiee, realiseeA, null);
        }
    }

    /**
     * @param type                    identifiant de la valeur du référentiel
     * @param libelleType             son libellé aujourd'hui — même désactivée, la valeur se relit
     * @param motifRectification      pourquoi cette note en rectifie une autre; absent d'une note
     *                                originale, d'une rectification à motif facultatif non motivée, et
     *                                d'une rectification consignée avant que le motif ne soit exigé —
     *                                l'écran le dit, il ne l'invente pas
     * @param tardive                 consignée au-delà du seuil de l'établissement (Devis 4.6)
     * @param delaiDeConsignationMinutes temps écoulé entre l'intervention et sa consignation
     * @param motifDeCorrectionExige  la règle de son type exige-t-elle un motif de correction (Devis 4.7)
     * @param addenda                 compléments rattachés, dans leur ordre (Devis 4.6)
     * @param service                 le service au titre duquel l'intervention a été faite, absent s'il n'a
     *                                pas été précisé (critère 3.6)
     */
    public record VueNote(String identifiant, String type, String libelleType, String resume,
                          int dureeMinutes, String alerteLiee, String noteRectifiee,
                          String motifRectification, String auteur, Instant realiseeA,
                          Instant consigneeA, boolean tardive, long delaiDeConsignationMinutes,
                          boolean motifDeCorrectionExige, List<VueAddenda> addenda, VueService service) {
    }

    /** Un service offert, par son identifiant et son libellé d'aujourd'hui — même désactivé, il se relit. */
    public record VueService(String identifiant, String libelle) {
    }

    public record VueAddenda(String identifiant, String texte, String auteur, Instant consigneA) {
    }

    /** Un type de note que la personne peut consigner : l'écran ne propose que ceux-là. */
    public record VueTypePermis(String identifiant, String code, String libelle, boolean motifDeCorrectionExige) {
    }

    /** Le texte qui remplace celui de la note, et pourquoi (Devis 4.7). */
    public record Rectification(String resume, String motif) {
    }

    @Journalise(ActeJournalise.CONSIGNER_INTERVENTION)
    public String consigner(ContexteAutorisation contexte, CommandeNote commande) {
        NoteIntervention note = preparer(contexte, commande);
        depot.consigner(note);
        return note.identifiant().toString();
    }

    /**
     * La note que la consignation écrirait, toutes les vérifications faites — permission, portée, suivi
     * ouvert, type actif, champ d'exercice —, sans l'écrire. L'inscription d'un brouillon (critère 4.5,
     * ADR-0057) passe par ici : une note rédigée progressivement obéit exactement aux mêmes règles qu'une
     * note écrite d'un trait, et l'écrit en même temps qu'elle ferme le brouillon.
     */
    public NoteIntervention preparer(ContexteAutorisation contexte, CommandeNote commande) {
        contexte.exigerPermission("dossier-sante.dossier.consigner", Role.ROLE_TS_INTERVENANT);
        UsagerInscrit inscrit = portee.exigerLEcriture(contexte, CONSIGNER, commande.usager());

        // Une note sur un usager sans suivi ouvert n'appartiendrait à aucun épisode : elle
        // n'apparaîtrait dans aucun rapport et serait, en pratique, perdue.
        depotEpisodes.episodeOuvertDe(contexte, commande.usager())
                .orElseThrow(() -> new RegleMetierViolee("refus.application.intervention.usager-aucun-suivi-ouvert-note-serait-rattachee",
                        "Cet usager n'a aucun suivi ouvert : la note ne serait rattachée à aucun "
                                + "épisode."));

        ValeurDeReferentiel type = referentiels.exigerActive(contexte.etablissement(),
                NoteIntervention.REFERENTIEL_DU_TYPE, commande.type());
        regles.consignation().exigerOuverte(contexte, NatureDeConsignation.TYPE_DE_NOTE, reference(type.id()));

        NoteIntervention note = NoteIntervention.consigner(inscrit.usager(),
                inscrit.etablissement(), type.id(), commande.resume(),
                Duration.ofMinutes(commande.dureeMinutes()), commande.alerteLiee(),
                contexte.identifiantUtilisateur(), commande.realiseeA(), horloge.instant());
        if (commande.service() == null) {
            return note;
        }
        return note.auService(referentiels.exigerActive(contexte.etablissement(),
                NoteIntervention.REFERENTIEL_DU_SERVICE, commande.service()).id());
    }

    /**
     * Ce type de note est-il ouvert à la personne (Devis 4.1)? Sert aux gabarits proposés : un gabarit dont
     * le type ne s'inscrirait pas n'est pas offert.
     */
    public boolean typeOuvert(ContexteAutorisation contexte, IdentifiantValeur type) {
        return regles.consignation().estOuverte(contexte, NatureDeConsignation.TYPE_DE_NOTE, reference(type));
    }

    /**
     * Les types de note actifs que la personne peut consigner, selon ses champs d'exercice (Devis 4.1).
     * Une liste de configuration, sans usager : l'acte clinique qui suit est journalisé.
     */
    public List<VueTypePermis> typesPermis(ContexteAutorisation contexte) {
        contexte.exigerPermission(CONSIGNER, Role.ROLE_TS_INTERVENANT);
        ChampsDExercice champs = regles.consignation().champsDe(contexte);
        return referentiels.referentiel(contexte.etablissement(), NoteIntervention.REFERENTIEL_DU_TYPE)
                .proposees(Optional.empty()).stream()
                .map(valeur -> Map.entry(valeur, regleDu(contexte, valeur.id())))
                .filter(entree -> entree.getValue().estOuverteA(champs))
                .map(entree -> new VueTypePermis(entree.getKey().id().valeur().toString(), entree.getKey().code(),
                        entree.getKey().libelles().francais(), entree.getValue().motifDeCorrectionExige()))
                .toList();
    }

    /**
     * Ajoute une note rectificative, motivée selon la règle de son type. L'originale demeure lisible et
     * inchangée, marquée comme rectifiée. L'acte est journalisé comme une rectification, non comme une
     * consignation : une revue de dossier cherche les corrections.
     */
    @Journalise(ActeJournalise.RECTIFIER_UNE_INTERVENTION)
    public String rectifier(ContexteAutorisation contexte, String identifiantNote,
                            Rectification rectificationDemandee) {
        contexte.exigerPermission("dossier-sante.dossier.consigner", Role.ROLE_TS_INTERVENANT);
        NoteIntervention originale = noteOuverte(contexte, identifiantNote);
        RegleDeConsignation regle = regles.consignation().exigerOuverte(contexte, NatureDeConsignation.TYPE_DE_NOTE,
                reference(originale.type()));

        NoteIntervention rectification = originale.rectifier(rectificationDemandee.resume(),
                regle.motif(rectificationDemandee.motif()), contexte.identifiantUtilisateur(), horloge.instant());
        depot.consigner(rectification);
        return rectification.identifiant().toString();
    }

    /**
     * Ajoute un addenda à une note (Devis 4.6) : un complément qui ne la corrige pas. La note reste
     * telle quelle, non rectifiée; l'addenda se lit avec elle. Mêmes droits que la consignation, et même
     * champ d'exercice que son type.
     */
    @Journalise(ActeJournalise.AJOUTER_UN_ADDENDA)
    public String completer(ContexteAutorisation contexte, String identifiantNote, String texte) {
        contexte.exigerPermission(CONSIGNER, Role.ROLE_TS_INTERVENANT);
        NoteIntervention note = noteOuverte(contexte, identifiantNote);
        regles.consignation().exigerOuverte(contexte, NatureDeConsignation.TYPE_DE_NOTE, reference(note.type()));

        AddendaDeNote addenda = note.completer(texte, contexte.identifiantUtilisateur(), horloge.instant());
        depot.ajouterAddenda(addenda);
        return addenda.identifiant().toString();
    }

    @Journalise(ActeJournalise.CONSULTER_LES_NOTES_D_INTERVENTION)
    public Page<VueNote> notesDe(ContexteAutorisation contexte, IdentifiantUsager usager,
                                 Pagination pagination) {
        contexte.exigerPermission("dossier-sante.dossier.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        portee.exiger(contexte, CONSULTER, usager);
        Function<IdentifiantValeur, ValeurDeReferentiel> types = referentiels.resolveur(
                contexte.etablissement(), NoteIntervention.REFERENTIEL_DU_TYPE);
        Function<IdentifiantValeur, ValeurDeReferentiel> services = referentiels.resolveur(
                contexte.etablissement(), NoteIntervention.REFERENTIEL_DU_SERVICE);
        Page<NoteIntervention> page = depot.notesDe(contexte, usager, pagination);
        Map<UUID, List<VueAddenda>> addenda = depot.addendaDe(contexte,
                        page.elements().stream().map(NoteIntervention::identifiant).toList()).stream()
                .collect(Collectors.groupingBy(AddendaDeNote::note, Collectors.mapping(
                        complement -> new VueAddenda(complement.identifiant().toString(), complement.texte(),
                                complement.auteur(), complement.consigneA()), Collectors.toList())));
        Duration seuil = regles.seuil().seuil(contexte.etablissement());
        Map<IdentifiantValeur, RegleDeConsignation> reglesParType = new HashMap<>();
        return page.transformer(note -> versVue(note, new Lecture(types.apply(note.type()),
                reglesParType.computeIfAbsent(note.type(), type -> regleDu(contexte, type)), seuil,
                addenda.getOrDefault(note.identifiant(), List.of()), note.service().map(services))));
    }

    /**
     * Charge d'intervention de l'établissement sur une période — alimente la section 12.
     *
     * <p>L'extraction n'y figure plus (DYN-09) : la porte du transport la lui refusait déjà, si bien
     * que le cas d'utilisation l'admettait sans qu'elle y ait jamais eu accès. Aligner la décision sur
     * ce qui s'appliquait réellement ne retire rien et permet d'ouvrir l'adresse à la permission
     * plutôt que de la rouvrir à un rôle de départ.
     */
    public DepotInterventions.ChargeIntervention charge(ContexteAutorisation contexte, int jours) {
        contexte.exigerPermission("dossier-sante.interventions.compter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT);
        Instant fin = horloge.instant();
        return depot.charge(contexte, fin.minus(Duration.ofDays(jours)), fin);
    }

    /** La note visée, de l'établissement de la personne et dans sa portée d'équipe. */
    private NoteIntervention noteOuverte(ContexteAutorisation contexte, String identifiantNote) {
        NoteIntervention note = depot.note(contexte, UUID.fromString(identifiantNote))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.intervention.note-introuvable",
                        "Note introuvable."));
        contexte.exigerMemeEtablissement(note.etablissement());
        portee.exiger(contexte, CONSIGNER, note.usager());
        return note;
    }

    private RegleDeConsignation regleDu(ContexteAutorisation contexte, IdentifiantValeur type) {
        return regles.consignation().regle(contexte.etablissement(), NatureDeConsignation.TYPE_DE_NOTE,
                reference(type));
    }

    private static String reference(IdentifiantValeur type) {
        return type.valeur().toString();
    }

    /** Ce qu'il faut, en plus de la note, pour la montrer. */
    private record Lecture(ValeurDeReferentiel type, RegleDeConsignation regle, Duration seuil,
                           List<VueAddenda> addenda, Optional<ValeurDeReferentiel> service) {
    }

    private static VueNote versVue(NoteIntervention note, Lecture lecture) {
        return new VueNote(note.identifiant().toString(), note.type().valeur().toString(),
                lecture.type().libelles().francais(),
                note.resume(), (int) note.duree().toMinutes(),
                note.alerte().map(UUID::toString).orElse(null),
                note.noteRectifiee() == null ? null : note.noteRectifiee().toString(),
                note.motifRectification(), note.auteur(), note.realiseeA(), note.consigneeA(),
                note.estTardive(lecture.seuil()), note.delaiDeConsignation().toMinutes(),
                lecture.regle().motifDeCorrectionExige(), lecture.addenda(),
                lecture.service().map(service -> new VueService(service.id().valeur().toString(),
                        service.libelles().francais())).orElse(null));
    }
}
