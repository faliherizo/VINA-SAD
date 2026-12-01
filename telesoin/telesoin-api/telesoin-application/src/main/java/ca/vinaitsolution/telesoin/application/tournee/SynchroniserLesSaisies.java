package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VueResultat;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VueSynchronisation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tournee.AttestationDeSignatureHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.DepotOperationsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.LotDeSynchronisation;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OccurrencesDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue.Emetteur;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue.Issue;
import ca.vinaitsolution.telesoin.domain.tournee.ReconciliationsDeTerrain;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Synchronisation par lot des saisies faites hors ligne (critère 6.9 du Devis, ADR-0050).
 *
 * <p><strong>Idempotente</strong> : chaque saisie porte l'identifiant que l'appareil lui a donné; une saisie
 * déjà reçue n'est pas rejouée, et l'issue rendue est celle de sa première réception. Un identifiant réemployé
 * pour une autre saisie refuse le lot entier, avant que rien n'y soit rejoué.
 *
 * <p><strong>Sans écrasement</strong> : une confirmation faite sur une version du service qui n'est plus la
 * bonne, ou qu'une règle métier refuse au retour du réseau, n'est pas appliquée. Elle est conservée au
 * journal des opérations et une tâche de réconciliation est ouverte pour l'équipe de l'occurrence. Une
 * saisie sans droit ou sans objet est refusée, et rien n'en est gardé.
 *
 * <p>Chaque saisie est rejouée par le cas d'utilisation de son module — confirmation (ADR-0043), note
 * (ADR-0039) — avec ses propres droits et sa propre trace au journal.
 */
public class SynchroniserLesSaisies {

    static final String SYNCHRONISER = "terrain.saisies.synchroniser";
    static final int LIBELLE_MAXIMAL = 500;

    private final Rejeu rejeu;
    private final DepotOperationsDeTerrain journal;
    private final Moyens moyens;

    /**
     * Ce par quoi une saisie est rejouée, toujours par un port.
     *
     * @param signatures conservation de l'attestation d'une note signée hors ligne (ADR-0171)
     */
    public record Rejeu(OccurrencesDeTerrain occurrences, ConfirmationsDeTerrain confirmations, NotesDeTerrain notes,
                        FormulairesDeTerrain formulaires, ReconciliationsDeTerrain reconciliations,
                        SignaturesDeTerrain signatures) {

        /**
         * Sans conservation des signatures : un banc qui n'envoie que des notes non signées. Une note signée y fait
         * échouer sa transaction : elle n'est jamais consignée sans sa preuve.
         */
        public Rejeu(OccurrencesDeTerrain occurrences, ConfirmationsDeTerrain confirmations, NotesDeTerrain notes,
                     FormulairesDeTerrain formulaires, ReconciliationsDeTerrain reconciliations) {
            this(occurrences, confirmations, notes, formulaires, reconciliations, SANS_CONSERVATION);
        }

        /** Sans formulaires. */
        public Rejeu(OccurrencesDeTerrain occurrences, ConfirmationsDeTerrain confirmations, NotesDeTerrain notes,
                     ReconciliationsDeTerrain reconciliations) {
            this(occurrences, confirmations, notes, FormulairesDeTerrain.AUCUN, reconciliations);
        }
    }

    private static final SignaturesDeTerrain SANS_CONSERVATION = (contexte, usager, attestation) -> {
        throw new IllegalStateException("Aucune conservation des signatures hors ligne n'est branchée.");
    };

    /** L'unité de travail, le calendrier de l'établissement et la source des identifiants : injectés. */
    public record Moyens(UniteDeTravail unite, CalendrierDesEtablissements calendrier, Supplier<UUID> identifiants) {
    }

    public SynchroniserLesSaisies(Rejeu rejeu, DepotOperationsDeTerrain journal, Moyens moyens) {
        this.rejeu = rejeu;
        this.journal = journal;
        this.moyens = moyens;
    }

    @Journalise(ActeJournalise.SYNCHRONISER_LES_SAISIES_DE_TERRAIN)
    public VueSynchronisation synchroniser(ContexteAutorisation contexte, List<CommandeDeSaisie> saisies) {
        contexte.exigerPermission(SYNCHRONISER, Role.ROLE_TS_INTERVENANT);
        if (saisies == null || saisies.stream().anyMatch(java.util.Objects::isNull)) {
            throw new RegleMetierViolee("refus.application.tournee.lot-synchronisation-contient-saisies-decrites",
                    "Un lot de synchronisation ne contient que des saisies décrites.");
        }
        new LotDeSynchronisation(saisies.stream().map(CommandeDeSaisie::operation).toList());
        Emetteur emetteur = new Emetteur(contexte.etablissement(), contexte.identifiantUtilisateur());
        Instant maintenant = moyens.calendrier().horlogeDe(contexte.etablissement()).instant();
        Map<UUID, OperationRecue> dejaRecues = dejaRecues(contexte, emetteur, saisies, maintenant);
        return new VueSynchronisation(saisies.stream().map(saisie -> {
            OperationRecue deja = dejaRecues.get(saisie.operation().identifiantClient());
            return deja != null ? vue(deja, true)
                    : vue(moyens.unite().executer(() -> rejouer(contexte, emetteur, saisie, maintenant)), false);
        }).toList());
    }

    /** Les saisies du lot déjà reçues; un identifiant réemployé pour une autre saisie refuse le lot. */
    private Map<UUID, OperationRecue> dejaRecues(ContexteAutorisation contexte, Emetteur emetteur,
                                                 List<CommandeDeSaisie> saisies, Instant maintenant) {
        Map<UUID, OperationRecue> recues = new HashMap<>();
        for (CommandeDeSaisie saisie : saisies) {
            OperationDeTerrain operation = saisie.operation();
            operation.exigerPasseeA(maintenant);
            exigerIntegre(contexte, saisie, maintenant);
            Optional<OperationRecue> recue = journal.recue(emetteur, operation.identifiantClient());
            if (recue.isPresent() && !operation.designeLaMemeSaisieQue(recue.get().operation())) {
                throw new IdentifiantClientDejaEmploye("L'identifiant " + operation.identifiantClient()
                        + " a déjà servi à une autre saisie : l'appareil doit en tirer un nouveau.");
            }
            recue.ifPresent(trouvee -> recues.put(operation.identifiantClient(), trouvee));
        }
        return recues;
    }

    /**
     * Une note signée hors ligne doit l'avoir été par la personne qui la transmet, à un instant plausible, sur le
     * contenu reçu (ADR-0171). Sinon le lot entier est refusé avant que rien n'y soit rejoué, comme une saisie datée
     * dans l'avenir : seul un appareil ou un transport altéré produit cet écart, et l'appareil garde sa file.
     */
    private static void exigerIntegre(ContexteAutorisation contexte, CommandeDeSaisie saisie, Instant maintenant) {
        if (saisie.note() != null) {
            saisie.note().signee(saisie.operation().occurrence())
                    .ifPresent(note -> note.exigerIntegre(contexte.identifiantUtilisateur(), maintenant));
        }
    }

    private OperationRecue rejouer(ContexteAutorisation contexte, Emetteur emetteur, CommandeDeSaisie saisie,
                                   Instant maintenant) {
        Optional<IdentifiantUsager> usager = Optional.empty();
        Issue issue;
        try {
            usager = rejeu.occurrences().usagerDe(contexte, saisie.operation().occurrence());
            issue = usager.map(visite -> appliquer(contexte, saisie, visite, maintenant))
                    .orElseGet(() -> Issue.refusee("Cette occurrence ne vise aucun usager : rien ne s'y saisit hors "
                            + "ligne."));
        } catch (RegleMetierViolee refus) {
            issue = conflit(contexte, saisie, refus.getMessage());
        } catch (AccesRefuse | RessourceIntrouvable refus) {
            issue = Issue.refusee(refus.getMessage());
        }
        OperationRecue recue = new OperationRecue(moyens.identifiants().get(), emetteur, saisie.operation(), usager,
                issue, maintenant);
        journal.consigner(recue);
        return recue;
    }

    private Issue appliquer(ContexteAutorisation contexte, CommandeDeSaisie saisie, IdentifiantUsager usager,
                            Instant maintenant) {
        OperationDeTerrain operation = saisie.operation();
        if (operation.nature() == NatureDOperation.NOTE_D_INTERVENTION) {
            consignerLaNote(contexte, saisie, usager, maintenant);
            return Issue.appliquee();
        }
        if (operation.nature() == NatureDOperation.FORMULAIRE) {
            rejeu.formulaires().remplir(contexte, usager, saisie.formulaire(), operation.saisieA());
            return Issue.appliquee();
        }
        int version = rejeu.occurrences().versionDuService(contexte, operation.occurrence());
        if (operation.estEnConflitAvec(version)) {
            return conflit(contexte, saisie, "Le service de cette visite a été confirmé ou corrigé depuis le "
                    + "téléchargement de la tournée (version %d attendue, %d trouvée)."
                    .formatted(operation.versionAttendue(), version));
        }
        rejeu.confirmations().confirmer(contexte, operation.occurrence(), saisie.confirmation());
        return Issue.appliquee();
    }

    /** La note au dossier et, si elle est signée, son attestation, dans la même transaction (ADR-0171). */
    private void consignerLaNote(ContexteAutorisation contexte, CommandeDeSaisie saisie, IdentifiantUsager usager,
                                 Instant maintenant) {
        String note = rejeu.notes().consigner(contexte, usager, saisie.note());
        saisie.note().signee(saisie.operation().occurrence()).ifPresent(signee -> rejeu.signatures().conserver(
                contexte, usager, new AttestationDeSignatureHorsLigne(moyens.identifiants().get(),
                        contexte.etablissement(), usager, UUID.fromString(note),
                        saisie.operation().identifiantClient(), signee.signature(), maintenant)));
    }

    /**
     * Conserve la saisie et ouvre la tâche de réconciliation. Si la tâche ne peut pas s'ouvrir — droit absent,
     * module éteint —, le conflit reste inscrit et visible à l'appareil : la saisie n'est pas perdue pour autant.
     */
    private Issue conflit(ContexteAutorisation contexte, CommandeDeSaisie saisie, String motif) {
        Optional<UUID> tache;
        try {
            tache = Optional.of(rejeu.reconciliations().ouvrir(contexte, saisie.operation().occurrence(),
                    libelle(saisie, motif), saisie.operation().identifiantClient()));
        } catch (RegleMetierViolee | AccesRefuse | RessourceIntrouvable echec) {
            tache = Optional.empty();
        }
        return Issue.enConflit(motif, tache, saisie.enClair(), SaisieRejouable.encoder(saisie));
    }

    static String libelle(CommandeDeSaisie saisie, String motif) {
        String nature = switch (saisie.operation().nature()) {
            case CONFIRMATION_DE_SERVICE -> "confirmation de service";
            case NOTE_D_INTERVENTION -> "note d'intervention";
            case FORMULAIRE -> "formulaire";
        };
        String libelle = "Saisie hors ligne à réconcilier (" + nature + ") : " + motif;
        return libelle.length() <= LIBELLE_MAXIMAL ? libelle : libelle.substring(0, LIBELLE_MAXIMAL - 1) + "…";
    }

    private static VueResultat vue(OperationRecue recue, boolean dejaRecue) {
        return new VueResultat(recue.operation().identifiantClient().toString(), recue.issue().nature(), dejaRecue,
                recue.issue().motif().orElse(null), recue.issue().tache().map(UUID::toString).orElse(null));
    }
}
