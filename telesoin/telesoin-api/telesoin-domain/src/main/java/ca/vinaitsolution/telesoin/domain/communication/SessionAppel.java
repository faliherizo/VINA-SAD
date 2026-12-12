package ca.vinaitsolution.telesoin.domain.communication;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Session d'appel audio ou vidéo entre l'équipe, l'usager et ses proches (section 10.6 de l'avis).
 *
 * <p>Trois invariants portés par cet agrégat :
 *
 * <ul>
 *   <li><strong>aucun appel n'est jamais enregistré</strong> — {@link #politiqueEnregistrement()}
 *       est une constante, non un réglage. Enregistrer créerait une catégorie de donnée sensible
 *       qui n'existait pas, et changerait la nature de ce que l'usager accepte quand il accepte un
 *       appel ;</li>
 *   <li><strong>un appel se rattache toujours à un usager</strong>, jamais à un salon anonyme :
 *       c'est ce qui rend l'appel journalisable au dossier, comme la section 10.6 l'exige ;</li>
 *   <li><strong>un appel non rejoint est « manqué », non « terminé »</strong>. La distinction porte
 *       une information clinique — trois appels manqués de suite ne sont pas trois appels réussis.</li>
 * </ul>
 *
 * <p>Le consentement et l'appartenance à l'établissement sont vérifiés <em>avant</em> l'entrée dans
 * cet agrégat, par la même politique d'accès au dossier que le reste de la plateforme. Dupliquer
 * cette règle ici la ferait diverger de l'originale.
 */
public final class SessionAppel {

    /**
     * Nombre maximal de participants.
     *
     * <p>Un appel de télésoin réunit l'usager, au plus deux intervenants et un proche aidant. Au
     * delà, ce n'est plus un appel de suivi mais une réunion, et la question de la confidentialité
     * change de nature : plafonner rend la limite visible plutôt que de la découvrir en production.
     */
    public static final int PARTICIPANTS_MAXIMUM = 6;

    /** Au-delà, un appel ouvert sans réponse est réputé manqué. */
    public static final Duration DELAI_DE_REPONSE = Duration.ofMinutes(2);

    /**
     * Au-delà, une conversation « en cours » est réputée abandonnée.
     *
     * <p>Rien ne prévient le serveur qu'un participant a fermé son écran plutôt que raccroché. Sans
     * cette borne, un appel entré en conversation restait rejoignable indéfiniment : le téléphone de
     * l'usager annonçait un appel de son équipe des heures après qu'elle eut raccroché, et chaque
     * essai les accumulait. Deux heures excèdent largement un appel de télésuivi, tout en laissant
     * une consultation longue se dérouler sans être interrompue par un balayage.
     */
    public static final Duration DUREE_MAXIMALE = Duration.ofHours(2);

    /**
     * Référentiel des natures d'appel, administré par l'établissement (FONC-T03, ex-énumération
     * {@code NatureAppel}).
     *
     * <p>La nature décide de qui peut ouvrir l'appel; un appel de télésurveillance programmé et un
     * appel déclenché par une alerte critique n'appellent ni la même urgence de réponse, ni la même
     * trace au dossier. L'établissement en nomme d'autres; le code n'en lit que l'attribut
     * {@link #ATTRIBUT_RESERVEE_A_L_EQUIPE}.
     */
    public static final String REFERENTIEL_DE_LA_NATURE = "nature-d-appel";

    /**
     * Attribut sémantique d'une nature : seule l'équipe clinique peut ouvrir un appel de cette
     * nature (ADR-0004).
     */
    public static final String ATTRIBUT_RESERVEE_A_L_EQUIPE = "reserveeALEquipe";

    private final UUID identifiant;
    private final IdentifiantUsager usager;
    private final IdentifiantEtablissement etablissement;
    private final IdentifiantValeur nature;
    private final boolean avecVideo;
    private final String ouvertPar;
    private final Instant ouvertA;
    private final UUID alerteLiee;

    private final Set<String> participants = new LinkedHashSet<>();
    private EtatAppel etat;
    private Instant demarreA;
    private Instant termineA;

    private SessionAppel(UUID identifiant, IdentifiantUsager usager,
                         IdentifiantEtablissement etablissement, IdentifiantValeur nature,
                         boolean avecVideo, String ouvertPar, Instant ouvertA, UUID alerteLiee) {
        this.identifiant = identifiant;
        this.usager = usager;
        this.etablissement = etablissement;
        this.nature = nature;
        this.avecVideo = avecVideo;
        this.ouvertPar = ouvertPar;
        this.ouvertA = ouvertA;
        this.alerteLiee = alerteLiee;
    }

    /** Ce qu'il faut pour ouvrir un appel, en un objet — la signature resterait sinon illisible. */
    public record Ouverture(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                            IdentifiantValeur nature, boolean avecVideo, String ouvertPar,
                            UUID alerteLiee) {
    }

    public static SessionAppel ouvrir(Ouverture ouverture, Instant maintenant) {
        if (ouverture == null || ouverture.usager() == null || ouverture.etablissement() == null) {
            throw new RegleMetierViolee("refus.domaine.communication.appel-porte-toujours-usager-etablissement-sans-eux",
                    "Un appel porte toujours son usager et son établissement : sans eux, il ne "
                            + "serait journalisable à aucun dossier.");
        }
        if (ouverture.nature() == null) {
            throw new RegleMetierViolee("refus.domaine.communication.nature-appel-obligatoire",
                    "La nature de l'appel est obligatoire.");
        }
        if (ouverture.ouvertPar() == null || ouverture.ouvertPar().isBlank()) {
            throw new RegleMetierViolee("refus.domaine.communication.ouverture-appel-toujours-imputable",
                    "L'ouverture d'un appel est toujours imputable.");
        }

        SessionAppel session = new SessionAppel(UUID.randomUUID(), ouverture.usager(),
                ouverture.etablissement(), ouverture.nature(), ouverture.avecVideo(),
                ouverture.ouvertPar(), maintenant, ouverture.alerteLiee());
        session.etat = EtatAppel.OUVERT;
        session.participants.add(ouverture.ouvertPar());
        return session;
    }

    /** Reconstitution depuis la persistance. */
    public record EtatPersisteAppel(EtatAppel etat, Set<String> participants, Instant demarreA,
                                    Instant termineA) {
    }

    public static SessionAppel reconstituer(UUID identifiant, IdentifiantUsager usager,
                                            IdentifiantEtablissement etablissement,
                                            IdentifiantValeur nature, boolean avecVideo, String ouvertPar,
                                            Instant ouvertA, UUID alerteLiee,
                                            EtatPersisteAppel persiste) {
        SessionAppel session = new SessionAppel(identifiant, usager, etablissement, nature,
                avecVideo, ouvertPar, ouvertA, alerteLiee);
        session.etat = persiste.etat();
        session.participants.addAll(persiste.participants() == null ? Set.of()
                : persiste.participants());
        session.demarreA = persiste.demarreA();
        session.termineA = persiste.termineA();
        return session;
    }

    /**
     * Fait entrer un participant.
     *
     * <p>Le second entrant fait passer l'appel à « en cours » : c'est le premier instant où deux
     * personnes peuvent se parler, et donc le seul début mesurable de la conversation. Compter
     * depuis l'ouverture gonflerait chaque durée du temps d'attente.
     */
    public void rejoindre(String participant, Instant maintenant) {
        if (participant == null || participant.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.communication.participant-toujours-identifie",
                    "Un participant est toujours identifié.");
        }
        if (etat.estTerminal()) {
            throw new RegleMetierViolee("refus.domaine.communication.appel-rejoint-plus",
                    "Cet appel est {{etat}} : il ne se rejoint plus.",
                    ParametreDeRefus.texte("etat", String.valueOf(etat.libelle().toLowerCase())));
        }
        if (!participants.contains(participant) && participants.size() >= PARTICIPANTS_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.communication.appel-accueille-plus-participants",
                    "Un appel n'accueille pas plus de {{participantsMaximum}} participants.",
                    ParametreDeRefus.texte("participantsMaximum", String.valueOf(PARTICIPANTS_MAXIMUM)));
        }

        participants.add(participant);
        if (etat == EtatAppel.OUVERT && participants.size() >= 2) {
            exigerTransition(EtatAppel.EN_COURS);
            etat = EtatAppel.EN_COURS;
            demarreA = maintenant;
        }
    }

    /**
     * Fait sortir un participant, et referme l'appel s'il ne reste personne.
     *
     * <p>Un salon vide n'est pas un appel qui continue. Il restait pourtant « en cours », donc
     * rejoignable, donc annoncé au domicile de l'usager comme un appel de son équipe — bien après
     * que celle-ci eut raccroché.
     *
     * <p>Le dernier sortant d'une conversation la <strong>termine</strong> ; celui qui repart d'un
     * appel que personne n'a rejoint l'<strong>annule</strong>. La distinction est celle qui compte
     * cliniquement : l'appelant qui renonce n'a pas rendu l'usager injoignable, et compter cela
     * comme un appel manqué fabriquerait un signal d'alerte à partir de rien.
     */
    public void quitter(String participant, Instant maintenant) {
        participants.remove(participant);
        if (!participants.isEmpty() || etat.estTerminal()) {
            return;
        }
        if (etat == EtatAppel.EN_COURS) {
            terminer(maintenant);
        } else {
            annuler(maintenant);
        }
    }

    /**
     * Raccroche l'appel pour tous (US-633) : la conversation engagée se termine, l'appel qui sonne encore s'annule.
     *
     * <p>« Raccrocher » pendant la sonnerie demandait de <em>terminer</em> un appel ouvert, transition interdite : le
     * refus était tu par l'écran, l'appel restait ouvert, et le téléphone de l'usager sonnait encore deux minutes
     * avant d'être compté manqué — un faux signal d'injoignabilité, fabriqué par l'appelant qui avait renoncé.
     */
    public void raccrocher(Instant maintenant) {
        if (etat == EtatAppel.OUVERT) {
            annuler(maintenant);
        } else {
            terminer(maintenant);
        }
    }

    public void terminer(Instant maintenant) {
        exigerTransition(EtatAppel.TERMINE);
        etat = EtatAppel.TERMINE;
        termineA = maintenant;
    }

    /**
     * Constate qu'aucun correspondant n'a rejoint.
     *
     * <p>Refusé avant le délai de réponse : marquer manqué un appel qui sonne encore produirait un
     * indicateur d'injoignabilité qui ne mesurerait que l'impatience de l'appelant.
     */
    public void marquerManque(Instant maintenant) {
        if (maintenant.isBefore(ouvertA.plus(DELAI_DE_REPONSE))) {
            throw new RegleMetierViolee("refus.domaine.communication.appel-sonne-encore-peut-etre-repute-manque",
                    "L'appel sonne encore : il ne peut être réputé manqué avant {{delaiDeReponse}} minutes.",
                    ParametreDeRefus.texte("delaiDeReponse", String.valueOf(DELAI_DE_REPONSE.toMinutes())));
        }
        exigerTransition(EtatAppel.MANQUE);
        etat = EtatAppel.MANQUE;
        termineA = maintenant;
    }

    public void annuler(Instant maintenant) {
        exigerTransition(EtatAppel.ANNULE);
        etat = EtatAppel.ANNULE;
        termineA = maintenant;
    }

    /**
     * Le correspondant décline l'appel qui sonne (US-633).
     *
     * <p>Seul un correspondant refuse : l'appelant qui renonce <em>annule</em>. Le laisser « refuser » son propre appel
     * attribuerait à l'usager un refus qu'il n'a jamais donné.
     */
    public void refuser(String correspondant, Instant maintenant) {
        if (correspondant == null || correspondant.isBlank() || correspondant.equals(ouvertPar)) {
            throw new RegleMetierViolee("refus.domaine.communication.seul-correspondant-refuse-appel",
                    "Seul un correspondant refuse un appel : l'appelant l'annule.");
        }
        exigerTransition(EtatAppel.REFUSE);
        etat = EtatAppel.REFUSE;
        termineA = maintenant;
    }

    private void exigerTransition(EtatAppel cible) {
        if (!etat.peutAllerVers(cible)) {
            throw new RegleMetierViolee("refus.domaine.communication.transition-appel-interdite",
                    "Transition d'appel interdite : {{etat}} -> {{cible}}.",
                    ParametreDeRefus.texte("etat", String.valueOf(etat)),
                    ParametreDeRefus.texte("cible", String.valueOf(cible)));
        }
    }

    /**
     * Durée de la conversation, du premier échange au raccroché.
     *
     * <p>Vide tant que l'appel n'a pas eu lieu : un appel manqué n'a pas duré zéro seconde, il n'a
     * pas duré. La nuance compte pour la charge d'intervention, où une moyenne diluée par des zéros
     * ferait paraître les appels plus courts qu'ils ne sont.
     */
    public Optional<Duration> duree() {
        return demarreA == null || termineA == null
                ? Optional.empty()
                : Optional.of(Duration.between(demarreA, termineA));
    }

    /** Toujours {@link PolitiqueEnregistrement#JAMAIS} — constante, non réglage. */
    public PolitiqueEnregistrement politiqueEnregistrement() {
        return PolitiqueEnregistrement.JAMAIS;
    }

    /**
     * Nom de salle transmis au serveur média.
     *
     * <p>Dérivé du seul identifiant d'appel : le serveur média ne doit rien apprendre du domaine
     * clinique — ni usager, ni établissement, ni motif.
     */
    public String nomDeSalle() {
        return "appel-" + identifiant;
    }

    public UUID identifiant() {
        return identifiant;
    }

    public IdentifiantUsager usager() {
        return usager;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    /** Valeur du référentiel {@link #REFERENTIEL_DE_LA_NATURE}. */
    public IdentifiantValeur nature() {
        return nature;
    }

    /**
     * Seule l'équipe clinique peut-elle ouvrir un appel de cette nature ?
     *
     * <p>Lu sur l'attribut, jamais sur le code de la valeur. Une nature qui ne porte pas l'attribut
     * est <strong>réservée</strong> : la porter à l'usager est une décision de l'établissement, non
     * l'effet d'un oubli. Laisser l'usager ouvrir un « suivi programmé » ferait de chaque appel
     * entrant une consultation non planifiée.
     */
    public static boolean estReserveeALEquipe(ValeurDeReferentiel nature) {
        return nature.attribut(ATTRIBUT_RESERVEE_A_L_EQUIPE).map(Boolean::parseBoolean).orElse(true);
    }

    public boolean avecVideo() {
        return avecVideo;
    }

    public String ouvertPar() {
        return ouvertPar;
    }

    public Instant ouvertA() {
        return ouvertA;
    }

    public Optional<UUID> alerteLiee() {
        return Optional.ofNullable(alerteLiee);
    }

    public Set<String> participants() {
        return Set.copyOf(participants);
    }

    public EtatAppel etat() {
        return etat;
    }

    public Optional<Instant> demarreA() {
        return Optional.ofNullable(demarreA);
    }

    public Optional<Instant> termineA() {
        return Optional.ofNullable(termineA);
    }

    /**
     * Cet appel peut-il encore être rejoint ?
     *
     * <p>Un appel qui sonne depuis plus longtemps que le délai de réponse ne mérite plus qu'on le
     * propose : l'appelant a raccroché ou fermé son écran, et rejoindre conduirait dans une salle
     * vide. Un appel <strong>déjà en cours</strong>, lui, reste rejoignable quelle que soit son
     * ancienneté — c'est une conversation qui dure, non une sonnerie sans réponse.
     */
    public boolean estRejoignableA(Instant maintenant) {
        if (etat == EtatAppel.EN_COURS) {
            return !estAbandonneA(maintenant);
        }
        return etat == EtatAppel.OUVERT && maintenant.isBefore(ouvertA.plus(DELAI_DE_REPONSE));
    }

    /** Cet appel a-t-il sonné dans le vide assez longtemps pour être déclaré manqué ? */
    public boolean aSonneDansLeVide(Instant maintenant) {
        return etat == EtatAppel.OUVERT && !maintenant.isBefore(ouvertA.plus(DELAI_DE_REPONSE));
    }

    /**
     * Cette conversation dure-t-elle depuis si longtemps qu'elle ne peut qu'avoir été abandonnée ?
     *
     * <p>Mesurée depuis le début de la conversation, non depuis l'ouverture : c'est l'instant où
     * quelqu'un a effectivement décroché, et le seul dont la durée soit interprétable.
     */
    public boolean estAbandonneA(Instant maintenant) {
        return etat == EtatAppel.EN_COURS && demarreA != null
                && !maintenant.isBefore(demarreA.plus(DUREE_MAXIMALE));
    }

    public boolean compte(String participant) {
        return participants.contains(participant);
    }
}
