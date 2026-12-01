package ca.vinaitsolution.telesoin.application.interfacage;

import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;
import ca.vinaitsolution.telesoin.domain.interfacage.AccuseHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDAccuse;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDErreurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotDeFichiers;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotMessagesDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.DirectionDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.EmetteurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.GabaritHl7ICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.LotHl7ICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface.Traitement;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageStatistiqueICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.RefusHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * La transmission des statistiques à I-CLSC (critère 2.6; addenda 1, Q6, Q7, Q22, Q23; ADR-0170) : chaque
 * intervention directe ou indirecte SAD d'un intervenant assigné, et chaque correction, part en message HL7 v2.x par
 * MLLP vers l'engin d'intégration Mirth; si le canal est indisponible, les messages qui n'ont pu partir sont déposés
 * en un fichier de lot HL7 — le repli par fichier.
 *
 * <p>Un message est d'abord consigné au journal d'interface, chiffré, et sa statistique lui est réservée — dans une
 * même transaction : une statistique n'appartient qu'à un message. Puis il est remis : l'accusé AA le dit traité, AE ou
 * AR le laissent en erreur ou rejeté avec l'explication de l'engin; un canal injoignable fait passer ce message et les
 * suivants du passage au fichier de repli. Un dépôt impossible laisse les messages en erreur, et ils sont remis à
 * l'identique — même identifiant de contrôle — au passage suivant ou par une reprise.
 */
public class TransmettreAICLSC implements SuivreLesInterfaces.RepriseSortante {

    /** Le flux sortant vers I-CLSC, au journal d'interface. */
    public static final String FLUX = "iclsc";
    /** Le type des lots TSI1 consignés avant l'ADR-0170 : ils se redéposent tels quels, jamais par MLLP. */
    static final String TYPE_DU_LOT_TSI1 = "ICLSC^LOT";
    static final int LIMITE = 500;
    private static final DateTimeFormatter HORODATAGE = DateTimeFormatter.ofPattern("yyyyMMddHHmmss", Locale.ROOT)
            .withZone(ZoneOffset.UTC);

    private final Sorties sorties;
    private final Reglage reglage;
    private final TransactionUnique transaction;
    private final Clock horloge;

    /** D'où viennent les statistiques, par où elles partent, où elles se consignent et comment elles se chiffrent. */
    public record Sorties(SourcesICLSC sources, EmetteurHl7 emetteur, DepotDeFichiers depot,
                          DepotMessagesDInterface journal, ChiffrementDesDonnees chiffrement) {
    }

    /** Le gabarit des messages (hypothèse réglable), le fuseau de chaque établissement et la source d'identifiants. */
    public record Reglage(GabaritHl7ICLSC gabarit, Function<IdentifiantEtablissement, ZoneId> fuseaux,
                          Supplier<UUID> identifiants) {
    }

    /** Ce qu'un passage a fait : les statistiques nouvelles, les messages en souffrance repris, ceux remis par fichier. */
    public record Bilan(int faits, int repris, int parFichier) {
    }

    private record Envoi(MessageDInterface message, byte[] octets) {

        String texte() {
            return new String(octets, StandardCharsets.UTF_8);
        }
    }

    private record Remise(List<MessageDInterface> suites, int parFichier) {
    }

    /** L'état du canal MLLP pendant un passage : une fois injoignable, il n'est plus tenté avant le passage suivant. */
    private static final class Canal {
        private Optional<String> panne = Optional.empty();
    }

    public TransmettreAICLSC(Sorties sorties, Reglage reglage, TransactionUnique transaction, Clock horloge) {
        this.sorties = sorties;
        this.reglage = reglage;
        this.transaction = transaction;
        this.horloge = horloge;
    }

    /** Un passage pour un établissement : consigner les statistiques nouvelles, puis tout remettre, souffrants d'abord. */
    public Bilan executer(IdentifiantEtablissement etablissement) {
        List<MessageDInterface> souffrants = enSouffrance(ContexteAutorisation.systeme(etablissement));
        List<FaitICLSC> faits = sorties.sources().enAttente(etablissement, LIMITE);
        List<MessageDInterface> nouveaux = faits.stream()
                .map(fait -> transaction.executer(() -> consigner(etablissement, fait))).toList();
        Remise remise = remettre(etablissement, Stream.concat(souffrants.stream(), nouveaux.stream()).toList(),
                MoteurHl7.SYSTEME);
        return new Bilan(faits.size(), souffrants.size(), remise.parFichier());
    }

    /** Remet un message tel qu'il a été consigné : par MLLP, ou par fichier si le canal est indisponible. */
    @Override
    public MessageDInterface reprendre(MessageDInterface message, String par) {
        return remettre(message.etablissement(), List.of(message), par).suites().getFirst();
    }

    private List<MessageDInterface> enSouffrance(ContexteAutorisation contexte) {
        Instant maintenant = horloge.instant();
        return Stream.of(StatutDeMessage.EN_ATTENTE, StatutDeMessage.EN_ERREUR)
                .flatMap(statut -> sorties.journal().rechercher(contexte, new DepotMessagesDInterface.Recherche(
                        Optional.of(FLUX), Optional.of(statut), Instant.EPOCH, maintenant, LIMITE)).stream())
                .toList();
    }

    private MessageDInterface consigner(IdentifiantEtablissement etablissement, FaitICLSC fait) {
        UUID identifiant = reglage.identifiants().get();
        Instant maintenant = horloge.instant();
        String controle = identifiant.toString().replace("-", "").substring(12).toUpperCase(Locale.ROOT);
        String texte = MessageStatistiqueICLSC.composer(fait, emission(etablissement, maintenant), controle);
        GabaritHl7ICLSC.Entete entete = reglage.gabarit().entete();
        MessageDInterface message = new MessageDInterface(identifiant, etablissement, FLUX, DirectionDeMessage.SORTANT,
                new MessageDInterface.Provenance(MoteurHl7.APPLICATION, entete.type(), controle, entete.version(),
                        Optional.of(maintenant)), maintenant, MoteurHl7.empreinte(texte), List.of(new Traitement(
                StatutDeMessage.EN_ATTENTE, CodeDAccuse.AE, Optional.empty(), "", "Statistique réservée ("
                + fait.nature() + ") : remise à faire.", MoteurHl7.SYSTEME, maintenant)));
        if (!sorties.journal().consigner(message, sorties.chiffrement().chiffrer(etablissement,
                texte.getBytes(StandardCharsets.UTF_8)))) {
            throw new IllegalStateException("Identifiant de contrôle I-CLSC déjà employé : " + controle);
        }
        sorties.sources().reserver(etablissement, fait, controle, identifiant);
        return message;
    }

    private Remise remettre(IdentifiantEtablissement etablissement, List<MessageDInterface> messages, String par) {
        Canal canal = new Canal();
        List<MessageDInterface> suites = new ArrayList<>();
        List<Envoi> enRepli = new ArrayList<>();
        for (MessageDInterface message : messages) {
            Envoi envoi = new Envoi(message, sorties.chiffrement().dechiffrer(message.etablissement(), sorties.journal()
                    .contenu(ContexteAutorisation.systeme(message.etablissement()), message.identifiant())));
            if (TYPE_DU_LOT_TSI1.equals(message.provenance().type())) {
                suites.add(redeposerLeLotTsi1(envoi, par));
            } else {
                emettre(envoi, par, canal).ifPresentOrElse(suites::add, () -> enRepli.add(envoi));
            }
        }
        List<MessageDInterface> parFichier = deposerEnRepli(etablissement, enRepli, canal, par);
        suites.addAll(parFichier);
        return new Remise(suites, (int) parFichier.stream().filter(suite -> suite.statut() == StatutDeMessage.TRAITE)
                .count());
    }

    private Optional<MessageDInterface> emettre(Envoi envoi, String par, Canal canal) {
        if (canal.panne.isPresent()) {
            return Optional.empty();
        }
        AccuseHl7.Reponse reponse;
        try {
            reponse = AccuseHl7.lire(sorties.emetteur().envoyer(envoi.texte()));
        } catch (RuntimeException injoignable) {
            canal.panne = Optional.of(injoignable.getClass().getSimpleName());
            return Optional.empty();
        }
        Traitement traitement = reponse.code() == CodeDAccuse.AA
                ? Traitement.traite("Reçu par l'engin d'intégration (MLLP, accusé AA).", par, horloge.instant())
                : Traitement.refuse(new RefusHl7(reponse.code(), CodeDErreurHl7.ERREUR_INTERNE, "",
                "Refusé par l'engin d'intégration (" + reponse.code() + ") : " + reponse.explication()), par,
                horloge.instant());
        return Optional.of(suivre(envoi.message(), traitement));
    }

    private List<MessageDInterface> deposerEnRepli(IdentifiantEtablissement etablissement, List<Envoi> envois,
                                                   Canal canal, String par) {
        if (envois.isEmpty()) {
            return List.of();
        }
        Instant maintenant = horloge.instant();
        LotHl7ICLSC lot = new LotHl7ICLSC(numero(etablissement, maintenant), emission(etablissement, maintenant),
                envois.stream().map(Envoi::texte).toList());
        String panne = "Canal MLLP indisponible (" + canal.panne.orElseThrow() + ")";
        Traitement traitement;
        try {
            sorties.depot().deposer(lot.nomDeFichier(), lot.contenu());
            traitement = Traitement.traite(panne + " : remis par fichier " + lot.nomDeFichier() + ".", par, maintenant);
        } catch (RuntimeException echec) {
            traitement = Traitement.refuse(RefusHl7.erreur(CodeDErreurHl7.ERREUR_INTERNE, "", panne
                    + " et dépôt impossible (" + echec.getClass().getSimpleName()
                    + ") : le message est conservé et sera remis."), par, maintenant);
        }
        Traitement retenu = traitement;
        return envois.stream().map(envoi -> suivre(envoi.message(), retenu)).toList();
    }

    private MessageDInterface redeposerLeLotTsi1(Envoi envoi, String par) {
        String fichier = envoi.message().provenance().identifiantDeMessage() + ".tsi";
        Traitement traitement;
        try {
            sorties.depot().deposer(fichier, envoi.octets());
            traitement = Traitement.traite("Lot TSI1 redéposé chez I-CLSC : " + fichier + ".", par, horloge.instant());
        } catch (RuntimeException echec) {
            traitement = Traitement.refuse(RefusHl7.erreur(CodeDErreurHl7.ERREUR_INTERNE, "", "Dépôt impossible ("
                    + echec.getClass().getSimpleName() + ") : le lot est conservé et sera redéposé."), par,
                    horloge.instant());
        }
        return suivre(envoi.message(), traitement);
    }

    private MessageDInterface suivre(MessageDInterface message, Traitement traitement) {
        MessageDInterface suite = message.reprendre(traitement);
        sorties.journal().ajouter(suite);
        return suite;
    }

    private MessageStatistiqueICLSC.Emission emission(IdentifiantEtablissement etablissement, Instant instant) {
        return new MessageStatistiqueICLSC.Emission(reglage.gabarit(), etablissement.code(), instant,
                reglage.fuseaux().apply(etablissement));
    }

    private String numero(IdentifiantEtablissement etablissement, Instant instant) {
        return "ICLSC-" + etablissement.code() + "-" + HORODATAGE.format(instant) + "-"
                + reglage.identifiants().get().toString().substring(30).toUpperCase(Locale.ROOT);
    }
}
