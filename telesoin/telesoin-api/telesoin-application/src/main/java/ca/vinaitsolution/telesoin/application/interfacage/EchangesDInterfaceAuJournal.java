package ca.vinaitsolution.telesoin.application.interfacage;

import ca.vinaitsolution.telesoin.domain.interfacage.BilanDeFlux;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotMessagesDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Devis 16.13 et 18.13 (ADR-0135) : chaque échange d'interface — message HL7 reçu ou émis, lot I-CLSC, note versée au
 * DCI — reste consigné au journal d'interface (19.14), et l'est aussi au journal d'utilisation de l'établissement s'il
 * le règle (paramètre {@value #PARAMETRE} du module « interfaces », vrai par défaut).
 *
 * <p>Au journal d'utilisation, seules les références : le flux, la direction, la source, le numéro de contrôle, le
 * statut et l'identifiant du message au journal d'interface — jamais le contenu, ni l'usager qu'il désigne. L'auteur
 * est celui du traitement (« systeme » à la réception, la personne qui reprend un message). Une panne du journal
 * d'utilisation ne défait pas l'échange : le journal d'interface le garde.
 */
public final class EchangesDInterfaceAuJournal implements DepotMessagesDInterface {

    /** Paramètre du module « interfaces » : verser aussi les échanges au journal d'utilisation. */
    public static final String PARAMETRE = "consignerAuJournalDUtilisation";

    private final DepotMessagesDInterface journalDInterface;
    private final DepotJournal journalDUtilisation;
    private final Predicate<IdentifiantEtablissement> aussiAuJournal;
    private final Supplier<UUID> identifiants;

    public EchangesDInterfaceAuJournal(DepotMessagesDInterface journalDInterface, DepotJournal journalDUtilisation,
                                       Predicate<IdentifiantEtablissement> aussiAuJournal, Supplier<UUID> identifiants) {
        this.journalDInterface = journalDInterface;
        this.journalDUtilisation = journalDUtilisation;
        this.aussiAuJournal = aussiAuJournal;
        this.identifiants = identifiants;
    }

    @Override
    public boolean consigner(MessageDInterface message, byte[] contenuChiffre) {
        boolean nouveau = journalDInterface.consigner(message, contenuChiffre);
        if (nouveau) {
            verser(message);
        }
        return nouveau;
    }

    @Override
    public void ajouter(MessageDInterface message) {
        journalDInterface.ajouter(message);
        verser(message);
    }

    @SuppressWarnings("java:S1181")
    private void verser(MessageDInterface message) {
        if (!aussiAuJournal.test(message.etablissement())) {
            return;
        }
        MessageDInterface.Traitement traitement = message.traitements().getLast();
        try {
            journalDUtilisation.consigner(new EntreeJournal(identifiants.get(), message.etablissement(),
                    traitement.par(), Set.of(), ActeJournalise.CONSIGNER_UN_ECHANGE_D_INTERFACE, null, traitement.le(),
                    0, true, null, precision(message, traitement)));
        } catch (RuntimeException indisponible) {
            // L'échange a eu lieu et le journal d'interface le garde; une panne du journal d'utilisation ne le défait pas.
        }
    }

    /** Les références de l'échange, tronquées à la colonne qui les reçoit. */
    static String precision(MessageDInterface message, MessageDInterface.Traitement traitement) {
        MessageDInterface.Provenance provenance = message.provenance();
        String references = "Flux %s, %s, source %s, n° %s, %s, message %s".formatted(message.flux(),
                message.direction(), provenance.source(), provenance.identifiantDeMessage(), traitement.statut(),
                message.identifiant());
        return references.length() <= EntreeJournal.PRECISION_MAXIMALE ? references
                : references.substring(0, EntreeJournal.PRECISION_MAXIMALE);
    }

    @Override
    public Optional<MessageDInterface> parProvenance(ContexteAutorisation contexte, String flux, String source,
                                                     String identifiantDeMessage) {
        return journalDInterface.parProvenance(contexte, flux, source, identifiantDeMessage);
    }

    @Override
    public Optional<MessageDInterface> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return journalDInterface.parIdentifiant(contexte, identifiant);
    }

    @Override
    public byte[] contenu(ContexteAutorisation contexte, UUID identifiant) {
        return journalDInterface.contenu(contexte, identifiant);
    }

    @Override
    public List<MessageDInterface> rechercher(ContexteAutorisation contexte, Recherche recherche) {
        return journalDInterface.rechercher(contexte, recherche);
    }

    @Override
    public List<BilanDeFlux> bilan(ContexteAutorisation contexte, Instant du, Instant au) {
        return journalDInterface.bilan(contexte, du, au);
    }
}
