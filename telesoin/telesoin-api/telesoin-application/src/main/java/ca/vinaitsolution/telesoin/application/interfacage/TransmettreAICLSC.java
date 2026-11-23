package ca.vinaitsolution.telesoin.application.interfacage;

import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDAccuse;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDErreurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotDeFichiers;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotMessagesDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.DirectionDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.LotICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface.Traitement;
import ca.vinaitsolution.telesoin.domain.interfacage.RefusHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * La transmission à I-CLSC (critère 2.6, ADR-0064) : les ouvertures, statuts, assignations et fermetures des demandes,
 * les interventions réalisées et leurs corrections, en lots déposés par transfert sécurisé de fichiers.
 *
 * <p>Un lot est d'abord consigné au journal d'interface, chiffré, et ses faits lui sont réservés — dans une même
 * transaction : un fait n'appartient qu'à un lot. Puis il est déposé; le dépôt réussi le dit traité, un échec le laisse
 * en erreur, et il est redéposé à l'identique au passage suivant ou par une reprise. Rien n'est perdu, rien n'est
 * transmis deux fois sous deux numéros.
 */
public class TransmettreAICLSC implements SuivreLesInterfaces.RepriseSortante {

    /** Le flux sortant vers I-CLSC, au journal d'interface. */
    public static final String FLUX = "iclsc";
    static final String TYPE = "ICLSC^LOT";
    private static final DateTimeFormatter HORODATAGE = DateTimeFormatter.ofPattern("yyyyMMddHHmmss", Locale.ROOT)
            .withZone(ZoneOffset.UTC);
    private static final int EN_SOUFFRANCE_MAXIMUM = 50;

    private final Sorties sorties;
    private final TransactionUnique transaction;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    /** D'où viennent les faits, où vont les lots, où ils se consignent et comment leur contenu se chiffre. */
    public record Sorties(SourcesICLSC sources, DepotDeFichiers depot, DepotMessagesDInterface journal,
                          ChiffrementDesDonnees chiffrement) {
    }

    /** Ce qu'un passage a fait : les faits transmis dans un lot nouveau, et les lots en souffrance repris. */
    public record Bilan(int faits, int lotsRepris) {
    }

    public TransmettreAICLSC(Sorties sorties, TransactionUnique transaction, Clock horloge,
                             Supplier<UUID> identifiants) {
        this.sorties = sorties;
        this.transaction = transaction;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /** Un passage pour un établissement : reprendre les lots en souffrance, puis transmettre les faits nouveaux. */
    public Bilan executer(IdentifiantEtablissement etablissement) {
        ContexteAutorisation contexte = ContexteAutorisation.systeme(etablissement);
        int repris = enSouffrance(contexte).stream().mapToInt(lot -> {
            reprendre(lot, MoteurHl7.SYSTEME);
            return 1;
        }).sum();
        List<FaitICLSC> faits = sorties.sources().enAttente(etablissement, LotICLSC.TAILLE_MAXIMALE);
        if (faits.isEmpty()) {
            return new Bilan(0, repris);
        }
        Instant maintenant = horloge.instant();
        LotICLSC lot = new LotICLSC(numero(etablissement, maintenant), etablissement, maintenant, faits);
        MessageDInterface consigne = transaction.executer(() -> consigner(lot));
        deposer(consigne, lot.contenu(), MoteurHl7.SYSTEME);
        return new Bilan(faits.size(), repris);
    }

    /** Redépose un lot à l'identique, tel qu'il a été consigné. */
    @Override
    public MessageDInterface reprendre(MessageDInterface lot, String par) {
        byte[] contenu = sorties.chiffrement().dechiffrer(lot.etablissement(),
                sorties.journal().contenu(ContexteAutorisation.systeme(lot.etablissement()), lot.identifiant()));
        return deposer(lot, contenu, par);
    }

    private List<MessageDInterface> enSouffrance(ContexteAutorisation contexte) {
        Instant maintenant = horloge.instant();
        return Stream.of(StatutDeMessage.EN_ATTENTE, StatutDeMessage.EN_ERREUR)
                .flatMap(statut -> sorties.journal().rechercher(contexte, new DepotMessagesDInterface.Recherche(
                        Optional.of(FLUX), Optional.of(statut), Instant.EPOCH, maintenant, EN_SOUFFRANCE_MAXIMUM))
                        .stream())
                .toList();
    }

    private MessageDInterface consigner(LotICLSC lot) {
        UUID identifiant = identifiants.get();
        byte[] contenu = lot.contenu();
        MessageDInterface message = new MessageDInterface(identifiant, lot.etablissement(), FLUX,
                DirectionDeMessage.SORTANT, new MessageDInterface.Provenance(MoteurHl7.APPLICATION, TYPE, lot.numero(),
                LotICLSC.FORMAT, Optional.of(lot.genereLe())), lot.genereLe(), MoteurHl7.empreinte(
                new String(contenu, java.nio.charset.StandardCharsets.UTF_8)), List.of(new Traitement(
                StatutDeMessage.EN_ATTENTE, CodeDAccuse.AE, Optional.empty(), "", lot.faits().size()
                + " fait(s) réservé(s) au lot; dépôt à faire.", MoteurHl7.SYSTEME, lot.genereLe())));
        if (!sorties.journal().consigner(message, sorties.chiffrement().chiffrer(lot.etablissement(), contenu))) {
            throw new IllegalStateException("Numéro de lot I-CLSC déjà employé : " + lot.numero());
        }
        sorties.sources().reserver(lot, identifiant);
        return message;
    }

    private MessageDInterface deposer(MessageDInterface lot, byte[] contenu, String par) {
        String fichier = lot.provenance().identifiantDeMessage() + ".tsi";
        Traitement traitement;
        try {
            sorties.depot().deposer(fichier, contenu);
            traitement = Traitement.traite("Lot déposé chez I-CLSC : " + fichier + ".", par, horloge.instant());
        } catch (RuntimeException echec) {
            traitement = Traitement.refuse(RefusHl7.erreur(CodeDErreurHl7.ERREUR_INTERNE, "", "Dépôt impossible ("
                    + echec.getClass().getSimpleName() + ") : le lot est conservé et sera redéposé."), par,
                    horloge.instant());
        }
        MessageDInterface suite = lot.reprendre(traitement);
        sorties.journal().ajouter(suite);
        return suite;
    }

    private String numero(IdentifiantEtablissement etablissement, Instant instant) {
        return "ICLSC-" + etablissement.code() + "-" + HORODATAGE.format(instant) + "-"
                + identifiants.get().toString().substring(30).toUpperCase(Locale.ROOT);
    }
}
