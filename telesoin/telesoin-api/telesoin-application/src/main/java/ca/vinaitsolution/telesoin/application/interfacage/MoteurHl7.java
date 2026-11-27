package ca.vinaitsolution.telesoin.application.interfacage;

import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;
import ca.vinaitsolution.telesoin.domain.interfacage.AccuseHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDAccuse;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDErreurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.CompteurDesInterfaces;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotMessagesDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.DirectionDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.EnTeteHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.FluxHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.HorodatageHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface.Traitement;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.RefusHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.TraitementDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Le moteur d'interface HL7 v2 (critères 19.3 à 19.6, ADR-0063) : il lit, admet, consigne, traite et accuse.
 *
 * <p>Rien n'est accusé AA avant d'être consigné : le message et son traitement s'écrivent dans la même transaction que
 * ce que le traitement produit. Un contenu en défaut (AE) et un rejet (AR) sont consignés eux aussi, avec leur code et
 * le segment en cause, et se reprennent. Si le journal lui-même est indisponible, l'accusé est un AR : l'émetteur
 * garde le message et le réémet — aucune perte silencieuse. Un message déjà traité qui revient est un doublon : on
 * lui rend le même accusé, sans retraiter.
 */
public class MoteurHl7 {

    /** Le nom de Télésoin comme application émettrice des accusés (MSH-3). */
    public static final String APPLICATION = "TELESOIN";
    static final String SYSTEME = "systeme";

    private final Journal journal;
    private final Traitements traitements;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    /** Où se consignent les messages, chiffrés, et ce qu'on en compte. */
    public record Journal(DepotMessagesDInterface depot, ChiffrementDesDonnees chiffrement,
                          TransactionUnique transaction, CompteurDesInterfaces compteur) {
    }

    /**
     * Ce qui traite les messages : les traitements offerts, les établissements où le module est actif, et le fuseau
     * de chacun (un horodatage sans décalage est à l'heure de l'établissement).
     */
    public record Traitements(List<TraitementDeMessage> offerts, Predicate<IdentifiantEtablissement> actif,
                              Function<IdentifiantEtablissement, ZoneId> fuseaux) {

        public Traitements {
            offerts = List.copyOf(offerts);
        }
    }

    public MoteurHl7(Journal journal, Traitements traitements, Clock horloge, Supplier<UUID> identifiants) {
        this.journal = journal;
        this.traitements = traitements;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /** Reçoit un message sur ce flux et rend son accusé, quoi qu'il arrive. */
    public String recevoir(FluxHl7 flux, String brut) {
        Instant recu = horloge.instant();
        AccuseHl7 accuse = new AccuseHl7(APPLICATION, identifiants.get().toString(), recu,
                traitements.fuseaux().apply(flux.etablissement()));
        Lecture lecture = Lecture.de(brut);
        try {
            Traitement traitement = lecture.refus().isPresent() ? illisible(flux, brut, lecture, recu)
                    : recevoirLisible(flux, brut, lecture.message().orElseThrow(), recu);
            return accuse.accuser(lecture.entete(), lecture.controle(), traitement.accuse(), refusDe(traitement));
        } catch (RuntimeException indisponible) {
            journal.compteur().indisponible(flux.code(), indisponible);
            return accuse.accuser(lecture.entete(), lecture.controle(), CodeDAccuse.AR, Optional.of(RefusHl7.rejet(
                    CodeDErreurHl7.ERREUR_INTERNE, "", "Réception momentanément impossible : réémettez le message.")));
        }
    }

    /**
     * Reprend un message non traité — à la main, ou parce que l'émetteur le réémet — avec le contenu consigné.
     *
     * @param par le compte qui reprend, ou {@code systeme} pour une réémission
     */
    public MessageDInterface reprendre(FluxHl7 flux, MessageDInterface message, String par) {
        ContexteAutorisation contexte = ContexteAutorisation.systeme(flux.etablissement());
        String brut = new String(journal.chiffrement().dechiffrer(flux.etablissement(),
                journal.depot().contenu(contexte, message.identifiant())), StandardCharsets.UTF_8);
        Instant maintenant = horloge.instant();
        try {
            return journal.transaction().executer(() -> {
                MessageDInterface repris = message.reprendre(Traitement.traite(
                        traiter(flux, MessageHl7.analyser(brut), message.identifiant(), message.recuLe()), par,
                        maintenant));
                journal.depot().ajouter(repris);
                return compte(flux, repris);
            });
        } catch (RefusHl7 refus) {
            return compte(flux, ajouter(message.reprendre(Traitement.refuse(refus, par, maintenant))));
        } catch (RuntimeException panne) {
            journal.compteur().panne(flux.code(), panne);
            return compte(flux, ajouter(message.reprendre(Traitement.refuse(panne(), par, maintenant))));
        }
    }

    private Traitement illisible(FluxHl7 flux, String brut, Lecture lecture, Instant recu) {
        String source = lecture.message().map(message -> message.segments().getFirst().champ(3))
                .filter(valeur -> !valeur.isBlank()).orElse("inconnue");
        MessageDInterface.Provenance provenance = new MessageDInterface.Provenance(source, "",
                "illisible-" + identifiants.get(), "", Optional.empty());
        Traitement rejet = Traitement.refuse(lecture.refus().orElseThrow(), SYSTEME, recu);
        consigner(flux, nouveau(flux, provenance, recu, brut, rejet), brut);
        return rejet;
    }

    private Traitement recevoirLisible(FluxHl7 flux, String brut, MessageHl7 message, Instant recu) {
        EnTeteHl7 entete = message.entete();
        ContexteAutorisation contexte = ContexteAutorisation.systeme(flux.etablissement());
        Optional<MessageDInterface> deja = journal.depot().parProvenance(contexte, flux.code(), entete.source(),
                entete.identifiant());
        if (deja.isPresent()) {
            return reemis(flux, deja.get(), brut, recu);
        }
        MessageDInterface.Provenance provenance = provenance(flux, entete);
        UUID identifiant = identifiants.get();
        try {
            return journal.transaction().executer(() -> {
                Traitement traite = Traitement.traite(traiter(flux, message, identifiant, recu), SYSTEME, recu);
                consigner(flux, new MessageDInterface(identifiant, flux.etablissement(), flux.code(),
                        DirectionDeMessage.ENTRANT, provenance, recu, empreinte(brut), List.of(traite)), brut);
                return traite;
            });
        } catch (RefusHl7 refus) {
            return consignerLeRefus(flux, nouveau(flux, provenance, recu, brut, Traitement.refuse(refus, SYSTEME, recu)),
                    brut);
        } catch (RuntimeException panne) {
            journal.compteur().panne(flux.code(), panne);
            return consignerLeRefus(flux, nouveau(flux, provenance, recu, brut, Traitement.refuse(panne(), SYSTEME,
                    recu)), brut);
        }
    }

    private Traitement consignerLeRefus(FluxHl7 flux, MessageDInterface refuse, String brut) {
        consigner(flux, refuse, brut);
        return refuse.dernier();
    }

    /** Le même message revient : doublon s'il est traité ou si son contenu diffère, reprise sinon. */
    private Traitement reemis(FluxHl7 flux, MessageDInterface deja, String brut, Instant recu) {
        if (!deja.empreinte().equals(empreinte(brut))) {
            ajouter(deja.doublon("Identifiant de message déjà employé pour un autre contenu : refusé.", SYSTEME, recu));
            journal.compteur().compter(flux.code(), deja.traitements().getLast().statut());
            return Traitement.refuse(RefusHl7.rejet(CodeDErreurHl7.TYPE_DE_DONNEE, "MSH",
                    "MSH-10 déjà employé par cette source pour un autre contenu : attribuez un nouvel identifiant."),
                    SYSTEME, recu);
        }
        if (!deja.peutEtreRepris()) {
            MessageDInterface doublon = ajouter(deja.doublon(
                    "Même message déjà reçu et traité : non retraité.", SYSTEME, recu));
            journal.compteur().compter(flux.code(), doublon.traitements().getLast().statut());
            return deja.dernier();
        }
        return reprendre(flux, deja, SYSTEME).dernier();
    }

    /** Admet le message sur ce flux, puis le confie au traitement qui le prend en charge. */
    private String traiter(FluxHl7 flux, MessageHl7 message, UUID identifiant, Instant recu) {
        EnTeteHl7 entete = message.entete();
        if (!traitements.actif().test(flux.etablissement())) {
            throw RefusHl7.rejet(CodeDErreurHl7.ERREUR_INTERNE, "MSH",
                    "Les interfaces ne sont pas activées pour l'établissement destinataire.");
        }
        if (!flux.autorise(entete.source())) {
            throw RefusHl7.rejet(CodeDErreurHl7.ERREUR_INTERNE, "MSH",
                    "Application émettrice « " + entete.source() + " » non autorisée sur ce flux (MSH-3).");
        }
        TraitementDeMessage traitement = traitements.offerts().stream()
                .filter(offert -> offert.code().equals(flux.traitement()) && offert.prendEnCharge(entete))
                .findFirst().orElseThrow(() -> RefusHl7.rejet(CodeDErreurHl7.TYPE_DE_MESSAGE_NON_PRIS_EN_CHARGE,
                        "MSH", "Type de message « " + entete.typeEtEvenement() + " » non pris en charge sur ce flux."));
        return traitement.traiter(ContexteAutorisation.systeme(flux.etablissement()),
                new TraitementDeMessage.Recu(identifiant, flux, message, recu));
    }

    private MessageDInterface.Provenance provenance(FluxHl7 flux, EnTeteHl7 entete) {
        Optional<Instant> date;
        try {
            date = HorodatageHl7.lire(entete.horodatage(), traitements.fuseaux().apply(flux.etablissement()), "MSH");
        } catch (RefusHl7 illisible) {
            date = Optional.empty();
        }
        return new MessageDInterface.Provenance(entete.source(), entete.typeEtEvenement(), entete.identifiant(),
                entete.version(), date);
    }

    private MessageDInterface nouveau(FluxHl7 flux, MessageDInterface.Provenance provenance, Instant recu,
                                      String brut, Traitement premier) {
        return new MessageDInterface(identifiants.get(), flux.etablissement(), flux.code(), DirectionDeMessage.ENTRANT,
                provenance, recu, empreinte(brut), List.of(premier));
    }

    /** Consigne un message nouveau; perdre la course contre une réception simultanée du même est un doublon. */
    private void consigner(FluxHl7 flux, MessageDInterface message, String brut) {
        if (!journal.depot().consigner(message, journal.chiffrement().chiffrer(flux.etablissement(),
                brut.getBytes(StandardCharsets.UTF_8)))) {
            throw RefusHl7.rejet(CodeDErreurHl7.ERREUR_INTERNE, "MSH",
                    "Réception simultanée du même message : réémettez-le pour obtenir son accusé.");
        }
        compte(flux, message);
    }

    private MessageDInterface ajouter(MessageDInterface message) {
        journal.depot().ajouter(message);
        return message;
    }

    private MessageDInterface compte(FluxHl7 flux, MessageDInterface message) {
        journal.compteur().compter(flux.code(), message.statut());
        return message;
    }

    private static RefusHl7 panne() {
        return RefusHl7.erreur(CodeDErreurHl7.ERREUR_INTERNE, "",
                "Erreur interne au traitement : le message est conservé et sera repris.");
    }

    private static Optional<RefusHl7> refusDe(Traitement traitement) {
        return traitement.code().map(code -> new RefusHl7(traitement.accuse(), code, traitement.segment(),
                traitement.description()));
    }

    static String empreinte(String brut) {
        try {
            return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(brut.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException absente) {
            throw new IllegalStateException("SHA-256 est exigé de toute JVM.", absente);
        }
    }

    /** Le message lu, son en-tête, ou le refus qui empêche de le lire. */
    private record Lecture(Optional<MessageHl7> message, Optional<EnTeteHl7> entete, Optional<RefusHl7> refus) {

        static Lecture de(String brut) {
            MessageHl7 message;
            try {
                message = MessageHl7.analyser(brut);
            } catch (RefusHl7 refus) {
                return new Lecture(Optional.empty(), Optional.empty(), Optional.of(refus));
            }
            try {
                return new Lecture(Optional.of(message), Optional.of(message.entete()), Optional.empty());
            } catch (RefusHl7 refus) {
                return new Lecture(Optional.of(message), Optional.empty(), Optional.of(refus));
            }
        }

        /** MSH-10 s'il se lit, l'en-tête fût-il refusé : MSA-2 le reprend (ADR-0152). */
        Optional<String> controle() {
            return message.flatMap(MessageHl7::identifiantDeControle);
        }
    }
}
