package ca.vinaitsolution.telesoin.application.communication.echanges;

import ca.vinaitsolution.telesoin.application.communication.echanges.AccesAuxEchanges.Lecteur;
import ca.vinaitsolution.telesoin.application.communication.echanges.PresentationDesEchanges.Entourage;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.Envoi;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.FichierRecu;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueFilOuvert;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueMessageDEchange;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Adresse;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges.Accuse;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges.GesteDeReaction;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.FormatDePiece;
import ca.vinaitsolution.telesoin.domain.communication.echanges.MessageDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.PieceDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Reaction;
import ca.vinaitsolution.telesoin.domain.communication.echanges.ReactionPosee;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Écrire dans un fil d'échanges (addenda 1, Q35; ADR-0182) : envoyer — au fil ou en réponse privée, avec des pièces —,
 * modifier son message, supprimer, réagir, marquer le fil lu. Chaque geste est journalisé par son fil et son message,
 * jamais par son texte.
 *
 * <p>Les pièces passent l'antivirus <strong>avant toute écriture</strong> : un envoi dont une pièce est refusée n'en
 * laisse aucune. Leur contenu est chiffré par la clé de l'établissement avant d'atteindre l'entrepôt.
 */
public class EchangerDansUnFil {

    /** Au-delà, ce n'est plus un message mais un dossier : les pièces du dossier ont leur propre chemin. */
    static final int PIECES_MAXIMUM = 5;

    private final SourcesDesEchanges sources;
    private final AccesAuxEchanges acces;
    private final ConsulterLesEchanges consulter;

    public EchangerDansUnFil(SourcesDesEchanges sources) {
        this.sources = sources;
        this.acces = new AccesAuxEchanges(sources);
        this.consulter = new ConsulterLesEchanges(sources);
    }

    @Journalise(ActeJournalise.ENVOYER_UN_ECHANGE)
    public VueMessageDEchange envoyer(ContexteAutorisation contexte, String filVise, Envoi envoi) {
        Lecteur lecteur = acces.exigerLAcces(contexte);
        Fil fil = acces.filLisible(contexte, lecteur, filVise);
        Instant maintenant = maintenant();
        fil.exigerDEcrire(lecteur.compte(), maintenant);
        List<FichierRecu> fichiers = envoi.fichiers() == null ? List.of() : envoi.fichiers();
        if (fichiers.size() > PIECES_MAXIMUM) {
            throw new RegleMetierViolee("refus.application.communication.echanges.trop-de-pieces",
                    "Un message porte au plus {{maximum}} pièces.",
                    ParametreDeRefus.texte("maximum", String.valueOf(PIECES_MAXIMUM)));
        }
        Map<PieceDEchange, byte[]> pieces = analyser(fichiers);
        List<MessageDEchange> lisibles = sources.depots().echanges().messages(contexte, fil.identifiant()).stream()
                .filter(message -> fil.dansLaPortee(lecteur.compte(), message)).toList();
        MessageDEchange message = MessageDEchange.envoyer(new MessageDEchange.Identite(identifiant(),
                fil.identifiant(), contexte.etablissement(), lecteur.compte(), maintenant), fil,
                new MessageDEchange.Contenu(envoi.texte(), adresse(envoi), List.copyOf(pieces.keySet())), lisibles);
        pieces.forEach((piece, contenu) -> sources.pieces().entrepot().deposer(contexte.etablissement(),
                piece.identifiant(), sources.pieces().chiffrement().chiffrer(contexte.etablissement(), contenu)));
        sources.depots().echanges().envoyer(message);
        return vue(contexte, fil, lecteur, message);
    }

    @Journalise(ActeJournalise.MODIFIER_UN_ECHANGE)
    public VueMessageDEchange modifier(ContexteAutorisation contexte, String filVise, String messageVise, String texte) {
        Lecteur lecteur = acces.exigerLAcces(contexte);
        Fil fil = acces.filLisible(contexte, lecteur, filVise);
        Instant maintenant = maintenant();
        fil.exigerDEcrire(lecteur.compte(), maintenant);
        MessageDEchange message = acces.messageLisible(contexte, fil, lecteur.compte(), messageVise);
        sources.depots().echanges().modifier(message, message.modifier(lecteur.compte(), texte, maintenant));
        return vue(contexte, fil, lecteur, message);
    }

    /** L'auteur, ou un modérateur du groupe, supprime; la place reste, « supprimé par … ». */
    @Journalise(ActeJournalise.SUPPRIMER_UN_ECHANGE)
    public VueMessageDEchange supprimer(ContexteAutorisation contexte, String filVise, String messageVise) {
        Lecteur lecteur = acces.exigerLAcces(contexte);
        Fil fil = acces.filLisible(contexte, lecteur, filVise);
        Instant maintenant = maintenant();
        fil.exigerDEcrire(lecteur.compte(), maintenant);
        MessageDEchange message = acces.messageLisible(contexte, fil, lecteur.compte(), messageVise);
        sources.depots().echanges().supprimer(message, message.supprimer(lecteur.compte(),
                fil.estModerateur(lecteur.compte(), maintenant), maintenant));
        return vue(contexte, fil, lecteur, message);
    }

    /** Réagir à un message lisible : la même réaction posée deux fois se retire. */
    @Journalise(ActeJournalise.REAGIR_A_UN_ECHANGE)
    public VueMessageDEchange reagir(ContexteAutorisation contexte, String filVise, String messageVise, String code) {
        Lecteur lecteur = acces.exigerLAcces(contexte);
        Reaction reaction = Reaction.de(code);
        Fil fil = acces.filLisible(contexte, lecteur, filVise);
        Instant maintenant = maintenant();
        fil.exigerDEcrire(lecteur.compte(), maintenant);
        MessageDEchange message = acces.messageLisible(contexte, fil, lecteur.compte(), messageVise);
        message.exigerNonSupprime();
        ReactionPosee posee = new ReactionPosee(message.identifiant(), lecteur.compte(), reaction);
        boolean dejaPosee = sources.depots().echanges().reactions(contexte, Set.of(fil.identifiant())).contains(posee);
        sources.depots().echanges().reagir(new GesteDeReaction(identifiant(), contexte.etablissement(),
                fil.identifiant(), posee, !dejaPosee, maintenant));
        return vue(contexte, fil, lecteur, message);
    }

    /** Tout le fil lu d'un coup : rattraper une garde ne demande pas quarante clics. */
    @Journalise(ActeJournalise.CONSULTER_LES_ECHANGES)
    public VueFilOuvert marquerLu(ContexteAutorisation contexte, String filVise) {
        Lecteur lecteur = acces.exigerLAcces(contexte);
        Fil fil = acces.filLisible(contexte, lecteur, filVise);
        Instant maintenant = maintenant();
        DepotEchanges depot = sources.depots().echanges();
        Set<UUID> dejaLus = PresentationDesEchanges.lusPar(depot.accuses(contexte, Set.of(fil.identifiant())),
                lecteur.compte());
        depot.messages(contexte, fil.identifiant()).stream()
                .filter(message -> fil.dansLaPortee(lecteur.compte(), message))
                .filter(message -> !message.auteur().equals(lecteur.compte()))
                .filter(message -> !dejaLus.contains(message.identifiant()))
                .forEach(message -> depot.accuser(new Accuse(contexte.etablissement(), fil.identifiant(),
                        message.identifiant(), lecteur.compte(), true, maintenant)));
        return new VueFilOuvert(fil.identifiant().toString(), false);
    }

    /** Chaque fichier passe l'antivirus, puis la reconnaissance de son format; rien n'est encore écrit. */
    private Map<PieceDEchange, byte[]> analyser(List<FichierRecu> fichiers) {
        Map<PieceDEchange, byte[]> pieces = new java.util.LinkedHashMap<>();
        for (FichierRecu fichier : fichiers) {
            byte[] contenu = fichier.contenu() == null ? new byte[0] : fichier.contenu();
            Analyse analyse = sources.pieces().antivirus().exigerAdmissible(fichier.nom(), contenu);
            FormatDePiece format = FormatDePiece.reconnaitre(contenu).orElseThrow(() -> new RegleMetierViolee(
                    "refus.application.communication.echanges.format-de-piece-non-reconnu",
                    "Format de fichier non reconnu : seuls PDF, PNG, JPEG et texte s'échangent."));
            pieces.put(new PieceDEchange(identifiant(), fichier.nom(), format, contenu.length,
                    ConsulterLesEchanges.empreinte(contenu), analyse.etat()), contenu);
        }
        return pieces;
    }

    private static Adresse adresse(Envoi envoi) {
        Optional<UUID> repondA = envoi.repondA() == null || envoi.repondA().isBlank() ? Optional.empty()
                : Optional.of(AccesAuxEchanges.cle(envoi.repondA(), "message"));
        return new Adresse(Optional.ofNullable(envoi.priveA()), repondA);
    }

    private VueMessageDEchange vue(ContexteAutorisation contexte, Fil fil, Lecteur lecteur, MessageDEchange message) {
        ConsulterLesEchanges.Lecture lecture = consulter.lire(contexte, List.of(fil));
        MessageDEchange relu = lecture.messages().getOrDefault(fil.identifiant(), new ArrayList<>()).stream()
                .filter(candidat -> candidat.identifiant().equals(message.identifiant())).findFirst().orElse(message);
        return PresentationDesEchanges.message(fil, relu, new Entourage(lecteur.compte(), lecture.accuses(),
                lecture.reactions(), acces.noms(contexte)));
    }

    private Instant maintenant() {
        return sources.temps().horloge().instant();
    }

    private UUID identifiant() {
        return sources.temps().identifiants().get();
    }
}
