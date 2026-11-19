package ca.vinaitsolution.telesoin.application.intervention;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.function.Function;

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
 * note qu'elle rectifie.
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
    private final PorteeDuDossier portee;
    private final Clock horloge;

    /** Les sources du cas d'utilisation, regroupées pour que le constructeur reste lisible. */
    public record Sources(DepotInterventions interventions, DepotEpisodesSuivi episodes,
                          ConsulterLesReferentiels referentiels) {
    }

    public DocumenterUneIntervention(Sources sources, PorteeDuDossier portee, Clock horloge) {
        this.depot = sources.interventions();
        this.depotEpisodes = sources.episodes();
        this.referentiels = sources.referentiels();
        this.portee = portee;
        this.horloge = horloge;
    }

    /** @param type identifiant d'une valeur active du référentiel des types d'intervention */
    public record CommandeNote(IdentifiantUsager usager, UUID type, String resume,
                               int dureeMinutes, UUID alerteLiee, Instant realiseeA) {
    }

    /**
     * @param type               identifiant de la valeur du référentiel
     * @param libelleType        son libellé aujourd'hui — même désactivée, la valeur se relit
     * @param motifRectification pourquoi cette note en rectifie une autre; absent d'une note
     *                           originale, et d'une rectification consignée avant que le motif ne
     *                           soit exigé — l'écran le dit, il ne l'invente pas
     */
    public record VueNote(String identifiant, String type, String libelleType, String resume,
                          int dureeMinutes, String alerteLiee, String noteRectifiee,
                          String motifRectification, String auteur, Instant realiseeA,
                          Instant consigneeA) {
    }

    /** Le texte qui remplace celui de la note, et pourquoi (Devis 4.7). */
    public record Rectification(String resume, String motif) {
    }

    @Journalise(ActeJournalise.CONSIGNER_INTERVENTION)
    public String consigner(ContexteAutorisation contexte, CommandeNote commande) {
        contexte.exigerPermission("dossier-sante.dossier.consigner", Role.ROLE_TS_INTERVENANT);
        portee.exiger(contexte, CONSIGNER, commande.usager());

        // Une note sur un usager sans suivi ouvert n'appartiendrait à aucun épisode : elle
        // n'apparaîtrait dans aucun rapport et serait, en pratique, perdue.
        depotEpisodes.episodeOuvertDe(contexte, commande.usager())
                .orElseThrow(() -> new RegleMetierViolee(
                        "Cet usager n'a aucun suivi ouvert : la note ne serait rattachée à aucun "
                                + "épisode."));

        ValeurDeReferentiel type = referentiels.exigerActive(contexte.etablissement(),
                NoteIntervention.REFERENTIEL_DU_TYPE, commande.type());

        NoteIntervention note = NoteIntervention.consigner(commande.usager(),
                contexte.etablissement(), type.id(), commande.resume(),
                Duration.ofMinutes(commande.dureeMinutes()), commande.alerteLiee(),
                contexte.identifiantUtilisateur(), commande.realiseeA(), horloge.instant());

        depot.consigner(note);
        return note.identifiant().toString();
    }

    /**
     * Ajoute une note rectificative, motivée. L'originale demeure lisible et inchangée, marquée
     * comme rectifiée. L'acte est journalisé comme une rectification, non comme une consignation :
     * une revue de dossier cherche les corrections.
     */
    @Journalise(ActeJournalise.RECTIFIER_UNE_INTERVENTION)
    public String rectifier(ContexteAutorisation contexte, String identifiantNote,
                            Rectification rectificationDemandee) {
        contexte.exigerPermission("dossier-sante.dossier.consigner", Role.ROLE_TS_INTERVENANT);

        NoteIntervention originale = depot.note(contexte, UUID.fromString(identifiantNote))
                .orElseThrow(() -> new RessourceIntrouvable("Note introuvable."));
        contexte.exigerMemeEtablissement(originale.etablissement());
        portee.exiger(contexte, CONSIGNER, originale.usager());

        NoteIntervention rectification = originale.rectifier(rectificationDemandee.resume(),
                rectificationDemandee.motif(), contexte.identifiantUtilisateur(), horloge.instant());
        depot.consigner(rectification);
        return rectification.identifiant().toString();
    }

    @Journalise(ActeJournalise.CONSULTER_LES_NOTES_D_INTERVENTION)
    public Page<VueNote> notesDe(ContexteAutorisation contexte, IdentifiantUsager usager,
                                 Pagination pagination) {
        contexte.exigerPermission("dossier-sante.dossier.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        portee.exiger(contexte, CONSULTER, usager);
        Function<IdentifiantValeur, ValeurDeReferentiel> types = referentiels.resolveur(
                contexte.etablissement(), NoteIntervention.REFERENTIEL_DU_TYPE);
        return depot.notesDe(contexte, usager, pagination)
                .transformer(note -> versVue(note, types.apply(note.type())));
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

    private static VueNote versVue(NoteIntervention note, ValeurDeReferentiel type) {
        return new VueNote(note.identifiant().toString(), note.type().valeur().toString(),
                type.libelles().francais(),
                note.resume(), (int) note.duree().toMinutes(),
                note.alerte().map(UUID::toString).orElse(null),
                note.noteRectifiee() == null ? null : note.noteRectifiee().toString(),
                note.motifRectification(), note.auteur(), note.realiseeA(), note.consigneeA());
    }
}
