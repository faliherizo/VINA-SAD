package ca.vinaitsolution.telesoin.application.communication;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.communication.DepotAppels;
import ca.vinaitsolution.telesoin.domain.communication.EmetteurJetonMedia;
import ca.vinaitsolution.telesoin.domain.communication.EtatAppel;
import ca.vinaitsolution.telesoin.domain.communication.JetonAccesMedia;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * Appels audio et vidéo entre l'équipe, l'usager et ses proches (section 10.6 de l'avis).
 *
 * <p>Le jeton d'accès au serveur média n'est émis qu'<strong>après</strong> vérification du
 * consentement, par la même politique que le reste du dossier. Le serveur média n'a donc aucune
 * décision d'autorisation à prendre : un proche sans consentement n'obtient jamais de jeton, et le
 * serveur média ne connaît rien du domaine clinique — il ne voit qu'un nom de salle opaque.
 *
 * <p>C'est ce partage qui permet d'employer un serveur média du commerce sans lui confier la moindre
 * règle de confidentialité.
 *
 * <p><strong>Portée</strong> (FONC-T01). L'historique et les appels ouverts d'un usager se lisent
 * sous le titre de consultation de son dossier, porté par l'équipe : un rôle limité à l'équipe ne
 * les lit que pour les usagers de ses équipes. Ouvrir ou rejoindre un appel est un acte de soin,
 * décidé par {@code communication.appels.participer} et porté de même : l'usager et le proche
 * consenti y gardent leur propre titre.
 */
public class PasserUnAppel {

    /** Un balayage doit passer inaperçu : il traite un lot, et repasse cinq minutes plus tard. */
    private static final int LOT_DE_BALAYAGE = 500;

    private final DepotAppels depot;
    private final PorteeDuDossier portee;
    private final EmetteurJetonMedia emetteurDeJetons;
    private final ConsulterLesReferentiels referentiels;
    private final Clock horloge;

    /** Les sources du cas d'utilisation, regroupées : quatre dépendances se permuteraient. */
    public record Sources(DepotAppels depot, PorteeDuDossier portee,
                          EmetteurJetonMedia emetteurDeJetons, ConsulterLesReferentiels referentiels) {
    }

    public PasserUnAppel(Sources sources, Clock horloge) {
        this.depot = sources.depot();
        this.portee = sources.portee();
        this.emetteurDeJetons = sources.emetteurDeJetons();
        this.referentiels = sources.referentiels();
        this.horloge = horloge;
    }

    public record VueAppel(String identifiant, String usager, String nature, String libelleNature,
                           boolean avecVideo, String etat, String libelleEtat, String ouvertPar,
                           Instant ouvertA, Instant termineA, List<String> participants,
                           Integer dureeSecondes, String alerteLiee, boolean enregistre) {
    }

    public record AccesAUnAppel(VueAppel appel, JetonAccesMedia jeton) {
    }

    /**
     * Ouvre un appel et rend le jeton de son initiateur.
     *
     * <p>La nature de l'appel décide de qui peut l'ouvrir : un usager ne programme pas un suivi, il
     * demande à être rappelé. Refuser cette distinction ferait de chaque appel entrant une
     * consultation non planifiée.
     *
     * <p>La nature est une valeur du référentiel de l'établissement : une nature désactivée ne se
     * choisit plus, et la réserve à l'équipe se lit sur son attribut, jamais sur son code.
     */
    @Journalise(ActeJournalise.OUVRIR_APPEL)
    public AccesAUnAppel ouvrir(ContexteAutorisation contexte, IdentifiantUsager usager,
                                UUID natureChoisie, boolean avecVideo, UUID alerteLiee) {
        Instant maintenant = horloge.instant();

        portee.exigerLAcces(contexte, usager, AccesAuDossier.Action.PARTICIPER_A_UN_APPEL);

        ValeurDeReferentiel nature = referentiels.exigerActive(contexte.etablissement(),
                SessionAppel.REFERENTIEL_DE_LA_NATURE, natureChoisie);
        if (SessionAppel.estReserveeALEquipe(nature)
                && !contexte.possedePermission("communication.appels.ouvrir", Role.ROLE_TS_INTERVENANT)) {
            throw new AccesRefuse("refus.application.communication.appel-nature-ouvre-initiative-equipe-clinique-vous",
                    "Un appel de nature « {{nature}} » s'ouvre à l'initiative de l'équipe clinique. Vous pouvez demander à être rappelé.",
                    ParametreDeRefus.texte("nature", String.valueOf(nature.libelles().francais())));
        }

        SessionAppel session = SessionAppel.ouvrir(new SessionAppel.Ouverture(usager,
                contexte.etablissement(), nature.id(), avecVideo, contexte.identifiantUtilisateur(),
                alerteLiee), maintenant);

        depot.enregistrer(session);

        return new AccesAUnAppel(versVue(session, libellesDesNatures(contexte)),
                emetteurDeJetons.emettre(session, contexte.identifiantUtilisateur(), true));
    }

    /**
     * Rejoint un appel et rend un jeton neuf.
     *
     * <p>Le jeton est émis à chaque entrée, jamais mis en cache côté client : sa durée de vie est
     * courte, et un jeton conservé serait un droit d'entrée dans une salle dont on est sorti.
     */
    @Journalise(ActeJournalise.REJOINDRE_APPEL)
    public AccesAUnAppel rejoindre(ContexteAutorisation contexte, String identifiantAppel) {
        Instant maintenant = horloge.instant();
        SessionAppel session = charger(contexte, identifiantAppel);

        // Rejoindre, non consulter : un appel vidéo entre dans le domicile de l'usager. Y faire
        // entrer quelqu'un qui n'a qu'un titre de lecture — un pilote clinique — reviendrait à
        // ouvrir sa caméra à une personne qu'il n'a jamais rencontrée.
        portee.exigerLAcces(contexte, session.usager(), AccesAuDossier.Action.PARTICIPER_A_UN_APPEL);

        session.rejoindre(contexte.identifiantUtilisateur(), maintenant);
        depot.enregistrer(session);

        return new AccesAUnAppel(versVue(session, libellesDesNatures(contexte)),
                emetteurDeJetons.emettre(session, contexte.identifiantUtilisateur(), true));
    }

    /**
     * Termine l'appel et rend sa vue, pour que les autres participants l'apprennent aussitôt.
     *
     * <p>Comme rejoindre, terminer, quitter, annuler ou refuser est un acte de soin sur l'appel d'un dossier : la
     * portée est reposée à chaque geste (US-633). Seul l'établissement était vérifié, et une intervenante hors de
     * l'équipe pouvait raccrocher l'appel d'un usager qu'elle ne suit pas.
     */
    @Journalise(ActeJournalise.TERMINER_APPEL)
    public VueAppel terminer(ContexteAutorisation contexte, String identifiantAppel) {
        SessionAppel session = chargerPourParticiper(contexte, identifiantAppel);
        session.raccrocher(horloge.instant());
        return enregistrer(contexte, session);
    }

    public VueAppel quitter(ContexteAutorisation contexte, String identifiantAppel) {
        SessionAppel session = chargerPourParticiper(contexte, identifiantAppel);
        session.quitter(contexte.identifiantUtilisateur(), horloge.instant());
        return enregistrer(contexte, session);
    }

    @Journalise(ActeJournalise.TERMINER_APPEL)
    public VueAppel annuler(ContexteAutorisation contexte, String identifiantAppel) {
        SessionAppel session = chargerPourParticiper(contexte, identifiantAppel);
        session.annuler(horloge.instant());
        return enregistrer(contexte, session);
    }

    /**
     * Le correspondant décline l'appel qui sonne (US-633) : l'appelant l'apprend aussitôt, et l'historique dit
     * « Refusé », ni manqué ni annulé.
     */
    @Journalise(ActeJournalise.TERMINER_APPEL)
    public VueAppel refuser(ContexteAutorisation contexte, String identifiantAppel) {
        SessionAppel session = chargerPourParticiper(contexte, identifiantAppel);
        session.refuser(contexte.identifiantUtilisateur(), horloge.instant());
        return enregistrer(contexte, session);
    }

    private SessionAppel chargerPourParticiper(ContexteAutorisation contexte, String identifiantAppel) {
        SessionAppel session = charger(contexte, identifiantAppel);
        portee.exigerLAcces(contexte, session.usager(), AccesAuDossier.Action.PARTICIPER_A_UN_APPEL);
        return session;
    }

    private VueAppel enregistrer(ContexteAutorisation contexte, SessionAppel session) {
        depot.enregistrer(session);
        return versVue(session, libellesDesNatures(contexte));
    }

    /**
     * Appels qu'un usager peut rejoindre <strong>en ce moment</strong>.
     *
     * <p>« En ce moment » exclut ceux qui ont dépassé le délai de réponse. Un appel ouvert n'est
     * refermé par personne quand l'appelant ferme simplement son onglet : sans ce filtre, la liste
     * s'allonge indéfiniment et l'écran finit par proposer de rejoindre une salle vide, ouverte une
     * heure plus tôt. C'est exactement ce qui s'est produit — l'usager répondait à un appel
     * périmé, entrait dans une salle où personne n'était, et l'appel en cours restait sans réponse.
     *
     * <p>Le filtre ne remplace pas la clôture : {@link #cloreLesAppelsSansReponse} rend l'état
     * conforme. Il la double, pour que l'écran reste juste même entre deux passages.
     */
    public List<VueAppel> appelsOuvertsDe(ContexteAutorisation contexte, IdentifiantUsager usager) {
        Instant maintenant = horloge.instant();
        portee.exigerLAcces(contexte, usager, AccesAuDossier.Action.CONSULTER);

        Function<IdentifiantValeur, ValeurDeReferentiel> natures = libellesDesNatures(contexte);
        return depot.appelsOuvertsDe(contexte, usager).stream()
                .filter(session -> session.estRejoignableA(maintenant))
                .map(session -> versVue(session, natures))
                .toList();
    }

    /**
     * Clôt les appels qui ont sonné dans le vide.
     *
     * <p>Marqués <strong>manqués</strong>, jamais terminés : un appel terminé de durée nulle est
     * indiscernable d'une conversation très brève, et l'on perdrait le signal le plus utile d'un
     * télésuivi — un usager devenu injoignable.
     *
     * @return le nombre d'appels clos, pour la journalisation d'exploitation
     */
    public int cloreLesAppelsSansReponse() {
        Instant maintenant = horloge.instant();
        List<SessionAppel> aClore = depot.appelsOuvertsExpires(maintenant, LOT_DE_BALAYAGE);

        aClore.forEach(session -> {
            session.marquerManque(maintenant);
            depot.enregistrer(session);
        });
        return aClore.size();
    }

    /**
     * Clôt les conversations abandonnées.
     *
     * <p>Marquées <strong>terminées</strong>, non manquées : quelqu'un a décroché, la conversation
     * a eu lieu. La compter comme manquée fabriquerait un signal d'injoignabilité à partir d'un
     * appel qui a abouti — exactement l'inverse de ce que la mesure sert à voir.
     *
     * <p>Distincte de {@link #cloreLesAppelsSansReponse} pour cette seule raison : les deux
     * balayages ferment des appels que personne n'a fermés, mais ils n'en disent pas la même chose.
     *
     * @return le nombre d'appels clos, pour la journalisation d'exploitation
     */
    public int cloreLesConversationsAbandonnees() {
        Instant maintenant = horloge.instant();
        List<SessionAppel> aClore = depot.appelsEnCoursAbandonnes(maintenant, LOT_DE_BALAYAGE);

        aClore.forEach(session -> {
            session.terminer(maintenant);
            depot.enregistrer(session);
        });
        return aClore.size();
    }

    public Page<VueAppel> historique(ContexteAutorisation contexte, IdentifiantUsager usager,
                                     Pagination pagination) {
        portee.exigerLAcces(contexte, usager, AccesAuDossier.Action.CONSULTER);
        Function<IdentifiantValeur, ValeurDeReferentiel> natures = libellesDesNatures(contexte);
        return depot.historique(contexte, usager, pagination)
                .transformer(session -> versVue(session, natures));
    }

    public DepotAppels.CompteursAppels compteurs(ContexteAutorisation contexte, int jours) {
        contexte.exigerPermission("communication.appels.compter",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_EXTRACTION);
        return depot.compteurs(contexte,
                horloge.instant().minus(java.time.Duration.ofDays(jours)));
    }

    private SessionAppel charger(ContexteAutorisation contexte, String identifiant) {
        UUID cle;
        try {
            cle = UUID.fromString(identifiant);
        } catch (IllegalArgumentException identifiantMalForme) {
            throw new RessourceIntrouvable("refus.application.communication.appel-introuvable",
                    "Appel introuvable : {{identifiant}}",
                    ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
        }
        SessionAppel session = depot.appel(contexte, cle)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.communication.appel-introuvable",
                        "Appel introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        contexte.exigerMemeEtablissement(session.etablissement());
        return session;
    }

    /**
     * Natures de l'établissement, chargées une fois pour une page d'appels, non une fois par ligne.
     *
     * <p>Une nature désactivée depuis l'appel se relit avec son libellé : l'historique dit ce qui a
     * eu lieu, non ce qui se choisit aujourd'hui.
     */
    private Function<IdentifiantValeur, ValeurDeReferentiel> libellesDesNatures(ContexteAutorisation contexte) {
        return referentiels.resolveur(contexte.etablissement(), SessionAppel.REFERENTIEL_DE_LA_NATURE);
    }

    private static VueAppel versVue(SessionAppel session,
                                    Function<IdentifiantValeur, ValeurDeReferentiel> natures) {
        return new VueAppel(
                session.identifiant().toString(),
                session.usager().toString(),
                session.nature().valeur().toString(),
                natures.apply(session.nature()).libelles().francais(),
                session.avecVideo(),
                session.etat().name(),
                session.etat().libelle(),
                session.ouvertPar(),
                session.ouvertA(),
                session.termineA().orElse(null),
                List.copyOf(session.participants()),
                session.duree().map(duree -> (int) duree.toSeconds()).orElse(null),
                session.alerteLiee().map(UUID::toString).orElse(null),
                // Toujours faux, et exposé pour que l'usager le lise à l'écran plutôt que de devoir
                // le croire sur parole.
                session.politiqueEnregistrement()
                        != ca.vinaitsolution.telesoin.domain.communication.PolitiqueEnregistrement.JAMAIS);
    }

    /** États encore joignables — sert au filtrage des listes. */
    public static boolean estJoignable(EtatAppel etat) {
        return !etat.estTerminal();
    }
}
