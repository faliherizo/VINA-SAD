package ca.vinaitsolution.telesoin.application.communication.echanges;

import ca.vinaitsolution.telesoin.application.communication.echanges.AccesAuxEchanges.Lecteur;
import ca.vinaitsolution.telesoin.application.communication.echanges.AccesAuxEchanges.Noms;
import ca.vinaitsolution.telesoin.application.communication.echanges.PresentationDesEchanges.Entourage;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.ContenuDePiece;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.DroitsDansLeFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueAnnuaireDesEchanges;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueAppelDeFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueDesDiscussions;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueDiscussion;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueDuFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VuePersonneDeLAnnuaire;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueTrouvaille;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.communication.echanges.AppelDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges.Accuse;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.LectureDesEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.MessageDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.PieceDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.ReactionPosee;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Lire les échanges entre intervenants (addenda 1, Q35; ADR-0182) : la colonne des discussions, un fil, la recherche,
 * l'annuaire, une pièce. Chaque lecture passe par la même règle de portée; chacune est journalisée, sans le texte.
 *
 * <p>La relève de la colonne vaut <strong>accusé de réception</strong> : ce qu'elle apporte est désormais « reçu »
 * pour son auteur. Ouvrir le fil, puis le marquer lu, en fait un message « lu ».
 */
public class ConsulterLesEchanges {

    /** En deçà, la recherche rendrait tout le fil. */
    static final int RECHERCHE_MINIMALE = 2;

    private final SourcesDesEchanges sources;
    private final AccesAuxEchanges acces;

    public ConsulterLesEchanges(SourcesDesEchanges sources) {
        this.sources = sources;
        this.acces = new AccesAuxEchanges(sources);
    }

    @Journalise(ActeJournalise.CONSULTER_LES_ECHANGES)
    public VueDesDiscussions discussions(ContexteAutorisation contexte) {
        Lecteur lecteur = acces.exigerLAcces(contexte);
        Instant maintenant = sources.temps().horloge().instant();
        List<Fil> fils = acces.filsConnus(contexte, lecteur, maintenant);
        Lecture lecture = lire(contexte, fils);
        accuserLaReception(lecteur.compte(), fils, lecture, maintenant);
        Noms noms = acces.noms(contexte);
        Set<UUID> vivants = sources.depots().appels().appelsVivants(contexte, fils.stream().map(Fil::identifiant)
                .toList()).stream().filter(appel -> !appel.expirerSi(maintenant)).map(AppelDeFil::fil)
                .collect(Collectors.toSet());
        List<VueDiscussion> discussions = fils.stream()
                .map(fil -> discussion(fil, lecteur.compte(), lecture, noms, vivants.contains(fil.identifiant())))
                .sorted(Comparator.comparing(VueDiscussion::dernierMessageLe,
                        Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(VueDiscussion::nom))
                .toList();
        return new VueDesDiscussions(discussions, discussions.stream().mapToInt(VueDiscussion::nonLus).sum(),
                !lecteur.estPartenaire() && AccesAuxEchanges.peutAnimer(contexte), !lecteur.estPartenaire());
    }

    @Journalise(ActeJournalise.CONSULTER_LES_ECHANGES)
    public VueDuFil fil(ContexteAutorisation contexte, String identifiant) {
        Lecteur lecteur = acces.exigerLAcces(contexte);
        Fil fil = acces.filLisible(contexte, lecteur, identifiant);
        return vueDuFil(contexte, fil, lecteur);
    }

    /** Le fil, tel que le lecteur le voit : partagé avec les gestes qui le rendent après avoir agi. */
    VueDuFil vueDuFil(ContexteAutorisation contexte, Fil fil, Lecteur lecteur) {
        Instant maintenant = sources.temps().horloge().instant();
        Lecture lecture = lire(contexte, List.of(fil));
        Noms noms = acces.noms(contexte);
        Entourage entourage = new Entourage(lecteur.compte(), lecture.accuses(), lecture.reactions(), noms);
        VueAppelDeFil appel = sources.depots().appels().appelsVivants(contexte, List.of(fil.identifiant())).stream()
                .filter(vivant -> !vivant.expirerSi(maintenant)).findFirst()
                .map(vivant -> PresentationDesEchanges.appel(vivant, lecteur.compte(), maintenant, noms)).orElse(null);
        boolean ecrire = fil.peutEcrire(lecteur.compte(), maintenant);
        return new VueDuFil(fil.identifiant().toString(), fil.nature().name(),
                PresentationDesEchanges.nomDuFil(fil, lecteur.compte(), noms), fil.estArchive(), lecteur.compte(),
                PresentationDesEchanges.participants(fil, maintenant, noms),
                lecture.lisibles(fil, lecteur.compte()).stream()
                        .map(message -> PresentationDesEchanges.message(fil, message, entourage)).toList(), appel,
                new DroitsDansLeFil(ecrire, ecrire && fil.estModerateur(lecteur.compte(), maintenant), ecrire));
    }

    /** Les messages lisibles qui contiennent le terme, accents et casse ignorés, les plus récents d'abord. */
    @Journalise(ActeJournalise.CONSULTER_LES_ECHANGES)
    public List<VueTrouvaille> rechercher(ContexteAutorisation contexte, String requete) {
        Lecteur lecteur = acces.exigerLAcces(contexte);
        if (requete == null || LectureDesEchanges.normaliser(requete).length() < RECHERCHE_MINIMALE) {
            throw new RegleMetierViolee("refus.application.communication.echanges.recherche-trop-courte",
                    "La recherche demande au moins {{minimum}} caractères.",
                    ParametreDeRefus.texte("minimum", String.valueOf(RECHERCHE_MINIMALE)));
        }
        Instant maintenant = sources.temps().horloge().instant();
        List<Fil> fils = acces.filsConnus(contexte, lecteur, maintenant);
        Lecture lecture = lire(contexte, fils);
        Noms noms = acces.noms(contexte);
        return fils.stream().flatMap(fil -> lecture.lisibles(fil, lecteur.compte()).stream()
                        .filter(message -> LectureDesEchanges.correspond(message, requete))
                        .map(message -> new VueTrouvaille(fil.identifiant().toString(),
                                PresentationDesEchanges.nomDuFil(fil, lecteur.compte(), noms),
                                message.identifiant().toString(), noms.de(message.auteur()), message.envoyeLe(),
                                LectureDesEchanges.apercu(message))))
                .sorted(Comparator.comparing(VueTrouvaille::envoyeLe).reversed())
                .toList();
    }

    /** Les collègues à qui écrire, et les comptes des partenaires actifs à inviter dans un groupe. */
    @Journalise(ActeJournalise.CONSULTER_LES_ECHANGES)
    public VueAnnuaireDesEchanges annuaire(ContexteAutorisation contexte) {
        Lecteur lecteur = acces.exigerUnePersonneDeLEtablissement(contexte);
        Noms noms = acces.noms(contexte);
        return new VueAnnuaireDesEchanges(acces.collegues(contexte, lecteur.compte(), noms).stream()
                .map(compte -> new VuePersonneDeLAnnuaire(compte.identifiant(), compte.nomAffichage(), null)).toList(),
                sources.annuaire().partenaires().admissibles(contexte).stream()
                        .map(admissible -> new VuePersonneDeLAnnuaire(admissible.compte(), noms.de(admissible.compte()),
                                admissible.nomDuPartenaire()))
                        .sorted(Comparator.comparing(VuePersonneDeLAnnuaire::partenaire).thenComparing(VuePersonneDeLAnnuaire::nom))
                        .toList());
    }

    /**
     * Le contenu d'une pièce d'un message lisible et non supprimé, déchiffré et revérifié contre son empreinte. La
     * même règle de visibilité que le message : une pièce d'une réponse privée à un autre est introuvable.
     */
    @Journalise(ActeJournalise.TELECHARGER_UNE_PIECE_D_ECHANGE)
    public ContenuDePiece piece(ContexteAutorisation contexte, String filVise, String pieceVisee) {
        Lecteur lecteur = acces.exigerLAcces(contexte);
        Fil fil = acces.filLisible(contexte, lecteur, filVise);
        UUID cle = AccesAuxEchanges.cle(pieceVisee, "pièce");
        PieceDEchange piece = sources.depots().echanges().messages(contexte, fil.identifiant()).stream()
                .filter(message -> fil.dansLaPortee(lecteur.compte(), message) && !message.estSupprime())
                .flatMap(message -> message.pieces().stream()).filter(candidate -> candidate.identifiant().equals(cle))
                .findFirst().orElseThrow(() -> new RessourceIntrouvable(
                        "refus.application.communication.echanges.piece-introuvable",
                        "Pièce introuvable dans ce fil : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(pieceVisee))));
        byte[] clair = sources.pieces().chiffrement().dechiffrer(contexte.etablissement(),
                sources.pieces().entrepot().lire(contexte.etablissement(), cle));
        if (!empreinte(clair).equals(piece.empreinte())) {
            throw new IllegalStateException("Le contenu de la pièce " + cle + " ne correspond plus à son empreinte.");
        }
        return new ContenuDePiece(piece.nom(), piece.format().typeDuContenu(), clair);
    }

    private VueDiscussion discussion(Fil fil, String lecteur, Lecture lecture, Noms noms, boolean appelEnCours) {
        List<MessageDEchange> lisibles = lecture.lisibles(fil, lecteur);
        Optional<MessageDEchange> dernier = lisibles.isEmpty() ? Optional.empty()
                : Optional.of(lisibles.get(lisibles.size() - 1));
        return new VueDiscussion(fil.identifiant().toString(), fil.nature().name(),
                PresentationDesEchanges.nomDuFil(fil, lecteur, noms),
                LectureDesEchanges.nonLus(fil, lecteur, lisibles, PresentationDesEchanges.lusPar(
                        lecture.accuses(), lecteur)),
                dernier.map(MessageDEchange::envoyeLe).orElse(null),
                dernier.map(message -> noms.de(message.auteur())).orElse(null),
                dernier.map(LectureDesEchanges::apercu).orElse(null), fil.estArchive(), appelEnCours);
    }

    /** Ce que la relève apporte devient « reçu » : les messages visibles d'autrui sans accusé de ce lecteur. */
    private void accuserLaReception(String lecteur, List<Fil> fils, Lecture lecture, Instant maintenant) {
        Set<UUID> dejaAccuses = PresentationDesEchanges.accusesPar(lecture.accuses(), lecteur);
        for (Fil fil : fils) {
            lecture.lisibles(fil, lecteur).stream()
                    .filter(message -> !message.auteur().equals(lecteur) && !message.estSupprime())
                    .filter(message -> !dejaAccuses.contains(message.identifiant()))
                    .forEach(message -> sources.depots().echanges().accuser(new Accuse(fil.etablissement(),
                            fil.identifiant(), message.identifiant(), lecteur, false, maintenant)));
        }
    }

    Lecture lire(ContexteAutorisation contexte, List<Fil> fils) {
        DepotEchanges depot = sources.depots().echanges();
        Set<UUID> identifiants = fils.stream().map(Fil::identifiant).collect(Collectors.toSet());
        Map<UUID, List<MessageDEchange>> messages = fils.stream().collect(Collectors.toMap(Fil::identifiant,
                fil -> depot.messages(contexte, fil.identifiant()), (premier, second) -> premier));
        return new Lecture(messages, identifiants.isEmpty() ? List.of() : depot.accuses(contexte, identifiants),
                identifiants.isEmpty() ? List.of() : depot.reactions(contexte, identifiants));
    }

    /** Les messages, accusés et réactions de fils lus d'un coup. */
    record Lecture(Map<UUID, List<MessageDEchange>> messages, List<Accuse> accuses, List<ReactionPosee> reactions) {

        List<MessageDEchange> lisibles(Fil fil, String lecteur) {
            return messages.getOrDefault(fil.identifiant(), List.of()).stream()
                    .filter(message -> fil.dansLaPortee(lecteur, message)).toList();
        }
    }

    static String empreinte(byte[] contenu) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenu));
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException(absent);
        }
    }
}
