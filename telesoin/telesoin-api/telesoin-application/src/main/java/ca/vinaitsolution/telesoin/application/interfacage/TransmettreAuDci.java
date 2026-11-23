package ca.vinaitsolution.telesoin.application.interfacage;

import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;
import ca.vinaitsolution.telesoin.domain.interfacage.AccuseHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDAccuse;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDErreurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotMessagesDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.DirectionDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.DocumentMdm;
import ca.vinaitsolution.telesoin.domain.interfacage.EmetteurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface.Traitement;
import ca.vinaitsolution.telesoin.domain.interfacage.NoteATransmettre;
import ca.vinaitsolution.telesoin.domain.interfacage.RefusHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesDCI;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Le versement des notes d'intervention au dossier clinique informatisé (critère 19.10, ADR-0066), en messages HL7 v2
 * MDM émis par MLLP. Chaque note est consignée au journal d'interface (flux {@code dci}, sortant, chiffrée) et réservée
 * dans une même transaction, puis émise; seul l'accusé AA du DCI la dit traitée — AE ou AR la laissent en erreur, avec
 * l'explication du DCI, et elle est réémise au passage suivant ou par une reprise.
 */
public class TransmettreAuDci implements SuivreLesInterfaces.RepriseSortante {

    /** Le flux sortant vers le DCI, au journal d'interface. */
    public static final String FLUX = "dci";
    static final int LIMITE = 200;

    private final Sorties sorties;
    private final TransactionUnique transaction;
    private final Function<IdentifiantEtablissement, ZoneId> fuseaux;
    private final Clock horloge;

    /** D'où viennent les notes, par où elles partent, où elles se consignent et comment elles se chiffrent. */
    public record Sorties(SourcesDCI sources, EmetteurHl7 emetteur, DepotMessagesDInterface journal,
                          ChiffrementDesDonnees chiffrement, Supplier<UUID> identifiants) {
    }

    /** Ce qu'un passage a fait : les notes émises, et les messages en souffrance repris. */
    public record Bilan(int emises, int repris) {
    }

    public TransmettreAuDci(Sorties sorties, TransactionUnique transaction,
                            Function<IdentifiantEtablissement, ZoneId> fuseaux, Clock horloge) {
        this.sorties = sorties;
        this.transaction = transaction;
        this.fuseaux = fuseaux;
        this.horloge = horloge;
    }

    /** Un passage pour un établissement : reprendre les messages en souffrance, puis émettre les notes nouvelles. */
    public Bilan executer(IdentifiantEtablissement etablissement) {
        ContexteAutorisation contexte = ContexteAutorisation.systeme(etablissement);
        List<MessageDInterface> souffrants = enSouffrance(contexte);
        souffrants.forEach(message -> reprendre(message, MoteurHl7.SYSTEME));
        List<NoteATransmettre> notes = sorties.sources().enAttente(etablissement, LIMITE);
        for (NoteATransmettre note : notes) {
            Instant maintenant = horloge.instant();
            String contenu = DocumentMdm.composer(note, etablissement.code(), maintenant,
                    fuseaux.apply(etablissement));
            MessageDInterface consigne = transaction.executer(() -> consigner(etablissement, note, contenu,
                    maintenant));
            emettre(consigne, contenu, MoteurHl7.SYSTEME);
        }
        return new Bilan(notes.size(), souffrants.size());
    }

    /** Réémet un message tel qu'il a été consigné. */
    @Override
    public MessageDInterface reprendre(MessageDInterface message, String par) {
        String contenu = new String(sorties.chiffrement().dechiffrer(message.etablissement(), sorties.journal()
                .contenu(ContexteAutorisation.systeme(message.etablissement()), message.identifiant())),
                StandardCharsets.UTF_8);
        return emettre(message, contenu, par);
    }

    private List<MessageDInterface> enSouffrance(ContexteAutorisation contexte) {
        Instant maintenant = horloge.instant();
        return Stream.of(StatutDeMessage.EN_ATTENTE, StatutDeMessage.EN_ERREUR)
                .flatMap(statut -> sorties.journal().rechercher(contexte, new DepotMessagesDInterface.Recherche(
                        Optional.of(FLUX), Optional.of(statut), Instant.EPOCH, maintenant, LIMITE)).stream())
                .toList();
    }

    private MessageDInterface consigner(IdentifiantEtablissement etablissement, NoteATransmettre note, String contenu,
                                       Instant maintenant) {
        UUID identifiant = sorties.identifiants().get();
        String type = note.rectifiee().isPresent() ? "MDM^T10" : "MDM^T02";
        MessageDInterface message = new MessageDInterface(identifiant, etablissement, FLUX, DirectionDeMessage.SORTANT,
                new MessageDInterface.Provenance(MoteurHl7.APPLICATION, type, note.note().toString(), "2.5",
                        Optional.of(maintenant)), maintenant, MoteurHl7.empreinte(contenu), List.of(new Traitement(
                StatutDeMessage.EN_ATTENTE, CodeDAccuse.AE, Optional.empty(), "", "Note réservée; émission à faire.",
                MoteurHl7.SYSTEME, maintenant)));
        if (!sorties.journal().consigner(message, sorties.chiffrement().chiffrer(etablissement,
                contenu.getBytes(StandardCharsets.UTF_8)))) {
            throw new IllegalStateException("Note déjà consignée pour le DCI : " + note.note());
        }
        sorties.sources().reserver(etablissement, note.note(), identifiant);
        return message;
    }

    private MessageDInterface emettre(MessageDInterface message, String contenu, String par) {
        Traitement traitement;
        try {
            AccuseHl7.Reponse reponse = AccuseHl7.lire(sorties.emetteur().envoyer(contenu));
            traitement = reponse.code() == CodeDAccuse.AA
                    ? Traitement.traite("Versée au DCI (accusé AA).", par, horloge.instant())
                    : Traitement.refuse(new RefusHl7(reponse.code(), CodeDErreurHl7.ERREUR_INTERNE, "",
                    "Refusée par le DCI (" + reponse.code() + ") : " + reponse.explication()), par, horloge.instant());
        } catch (RuntimeException injoignable) {
            traitement = Traitement.refuse(RefusHl7.erreur(CodeDErreurHl7.ERREUR_INTERNE, "", "Émission impossible ("
                    + injoignable.getClass().getSimpleName() + ") : la note est conservée et sera réémise."), par,
                    horloge.instant());
        }
        MessageDInterface suite = message.reprendre(traitement);
        sorties.journal().ajouter(suite);
        return suite;
    }
}
