package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.tournee.ServicesDeLaReconciliation.EtatDuService;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaReconciliation.VueDecision;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaReconciliation.VueReconciliation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tournee.ConflitDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.DecisionDeReconciliation;
import ca.vinaitsolution.telesoin.domain.tournee.DepotConflitsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OccurrencesDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

/**
 * Réconciliation d'une saisie de terrain en conflit (critère 6.9 du Devis, ADR-0084), ouverte depuis la tâche
 * {@code SYNCHRONISATION} que le conflit a fait naître.
 *
 * <p>L'équipe lit, côte à côte, ce que l'intervenant a saisi hors ligne et l'état de la visite au serveur. Elle
 * <strong>applique</strong> la saisie sous la version du service qu'elle a lue — refusé si le service a changé
 * depuis (409) —, ou l'<strong>écarte</strong> avec un motif. La saisie est rejouée par le module qui tient la
 * donnée, avec les droits de la personne qui décide; la décision est consignée en ajout seul à côté de la saisie,
 * journalisée, et achève la tâche. Le tout est une unité de travail : une saisie rejouée sans sa décision, ou
 * l'inverse, ne peut pas rester.
 */
public class ReconcilierLesSaisies {

    static final String RECONCILIER = "terrain.saisies.reconcilier";

    private final Ports ports;
    private final Moyens moyens;

    /** Ce que la réconciliation lit et ce par quoi elle rejoue, toujours par un port. */
    public record Ports(DepotConflitsDeTerrain conflits, OccurrencesDeTerrain occurrences,
                        ServicesDeLaReconciliation services, NotesDeTerrain notes, FormulairesDeTerrain formulaires,
                        TachesDeReconciliation taches) {

        /** Sans formulaires. */
        public Ports(DepotConflitsDeTerrain conflits, OccurrencesDeTerrain occurrences,
                     ServicesDeLaReconciliation services, NotesDeTerrain notes, TachesDeReconciliation taches) {
            this(conflits, occurrences, services, notes, FormulairesDeTerrain.AUCUN, taches);
        }
    }

    /** L'unité de travail et le calendrier de l'établissement : injectés. */
    public record Moyens(UniteDeTravail unite, CalendrierDesEtablissements calendrier) {
    }

    public ReconcilierLesSaisies(Ports ports, Moyens moyens) {
        this.ports = ports;
        this.moyens = moyens;
    }

    /** Le conflit né de cette tâche, ses deux côtés et sa décision s'il y en a une. */
    @Journalise(ActeJournalise.CONSULTER_UNE_SAISIE_EN_CONFLIT)
    public VueReconciliation consulter(ContexteAutorisation contexte, String tache) {
        return vue(contexte, lire(contexte, tache), null);
    }

    /**
     * Applique la saisie sous la version lue.
     *
     * @param versionLue version du service que l'écran montrait
     */
    @Journalise(ActeJournalise.APPLIQUER_UNE_SAISIE_EN_CONFLIT)
    public VueReconciliation appliquer(ContexteAutorisation contexte, String tache, Integer versionLue) {
        if (versionLue == null) {
            throw new RegleMetierViolee("refus.application.tournee.dites-sous-quelle-version-service-vous-avez",
                    "Dites sous quelle version du service vous avez lu la visite.");
        }
        Lecture lecture = lire(contexte, tache);
        ConflitDeTerrain conflit = lecture.conflit();
        boolean achevee = moyens.unite().executer(() -> {
            int actuelle = ports.occurrences().versionDuService(contexte, lecture.occurrence());
            DecisionDeReconciliation decision = conflit.appliquer(contexte.identifiantUtilisateur(),
                    maintenant(contexte), versionLue, actuelle);
            rejouer(contexte, conflit);
            ports.conflits().decider(decision);
            return ports.taches().achever(contexte, lecture.tache(), lecture.fait(),
                    "Saisie hors ligne de " + conflit.recue().emetteur().intervenant() + " appliquée au dossier.");
        });
        return vue(contexte, lire(contexte, tache), achevee);
    }

    /** Écarte la saisie, avec son motif : elle reste lisible au journal des opérations. */
    @Journalise(ActeJournalise.ECARTER_UNE_SAISIE_EN_CONFLIT)
    public VueReconciliation ecarter(ContexteAutorisation contexte, String tache, String motif) {
        Lecture lecture = lire(contexte, tache);
        DecisionDeReconciliation decision = lecture.conflit().ecarter(contexte.identifiantUtilisateur(),
                maintenant(contexte), motif);
        boolean achevee = moyens.unite().executer(() -> {
            ports.conflits().decider(decision);
            return ports.taches().achever(contexte, lecture.tache(), lecture.fait(),
                    "Saisie hors ligne écartée : " + decision.motif().orElseThrow());
        });
        return vue(contexte, lire(contexte, tache), achevee);
    }

    /** Le conflit et l'état de sa visite; lire l'état exige les droits du module des services rendus. */
    private Lecture lire(ContexteAutorisation contexte, String tache) {
        contexte.exigerPermission(RECONCILIER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        UUID cle = cle(tache);
        ConflitDeTerrain conflit = ports.conflits().deLaTache(contexte.etablissement(), cle)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.tournee.aucune-saisie-conflit-tache",
                        "Aucune saisie en conflit pour cette tâche : {{tache}}",
                        ParametreDeRefus.texte("tache", String.valueOf(tache))));
        return new Lecture(cle, conflit, ports.services().etat(contexte, conflit.recue().operation().occurrence()));
    }

    private void rejouer(ContexteAutorisation contexte, ConflitDeTerrain conflit) {
        CommandeDeSaisie saisie = relue(conflit).orElseThrow(() -> new RegleMetierViolee("refus.application.tournee.saisie-ete-recue-avant-serveur-garde-sous",
                "Cette saisie a été reçue "
                + "avant que le serveur la garde sous une forme rejouable : reprenez-la à la main, puis écartez-la."));
        OperationDeTerrain operation = saisie.operation();
        switch (operation.nature()) {
            case CONFIRMATION_DE_SERVICE -> ports.services().verser(contexte, operation.occurrence(),
                    saisie.confirmation(), provenance(conflit, saisie.confirmation(), fuseau(contexte)));
            case NOTE_D_INTERVENTION -> ports.notes().consigner(contexte, conflit.usager(), saisie.note());
            // ADR-0143 : appliquer, c'est retenir la saisie après avoir vu l'écart avec le dossier qui l'a mise en
            // conflit; la comparer encore la refuserait pour la même raison.
            case FORMULAIRE -> ports.formulaires().remplir(contexte, conflit.usager(),
                    saisie.formulaire().sansPreremplissages(), operation.saisieA());
        }
    }

    private static Optional<CommandeDeSaisie> relue(ConflitDeTerrain conflit) {
        return conflit.recue().issue().rejouable()
                .map(forme -> SaisieRejouable.decoder(conflit.recue().operation(), forme));
    }

    private static String provenance(ConflitDeTerrain conflit, SaisieDeConfirmation saisie, ZoneId fuseau) {
        return "Saisie hors ligne de %s du %s, réconciliée (ADR-0084)%s".formatted(
                conflit.recue().emetteur().intervenant(),
                LocalDateTime.ofInstant(conflit.recue().operation().saisieA(), fuseau).withSecond(0).withNano(0),
                saisie.preuve() == null ? "" : "; " + saisie.preuve().enClair());
    }

    private VueReconciliation vue(ContexteAutorisation contexte, Lecture lecture, Boolean achevee) {
        ConflitDeTerrain conflit = lecture.conflit();
        OperationDeTerrain operation = conflit.recue().operation();
        Optional<CommandeDeSaisie> relue = lisible(conflit);
        return new VueReconciliation(lecture.tache().toString(), operation.occurrence().toString(),
                conflit.usager().valeur().toString(), conflit.recue().emetteur().intervenant(),
                operation.nature().name(), PresentationDeLaReconciliation.enClair(operation.nature()),
                operation.saisieA(), conflit.recue().recueA(), conflit.recue().issue().motif().orElse(null),
                PresentationDeLaReconciliation.saisie(conflit, relue, lecture.etat(), fuseau(contexte)),
                PresentationDeLaReconciliation.serveur(lecture.etat()), operation.versionAttendue(),
                ports.occurrences().versionDuService(contexte, operation.occurrence()), relue.isPresent(),
                conflit.decision().map(prise -> new VueDecision(prise.sens().name(),
                        prise.versionDuService().orElse(null), prise.motif().orElse(null), prise.decidePar(),
                        prise.decideeA())).orElse(null), achevee);
    }

    /** La saisie relue; une forme illisible se montre en clair et ne peut qu'être écartée. */
    private static Optional<CommandeDeSaisie> lisible(ConflitDeTerrain conflit) {
        try {
            return relue(conflit);
        } catch (RegleMetierViolee illisible) {
            return Optional.empty();
        }
    }

    private Instant maintenant(ContexteAutorisation contexte) {
        return moyens.calendrier().horlogeDe(contexte.etablissement()).instant();
    }

    private ZoneId fuseau(ContexteAutorisation contexte) {
        return moyens.calendrier().horlogeDe(contexte.etablissement()).getZone();
    }

    private static UUID cle(String tache) {
        try {
            return UUID.fromString(tache);
        } catch (IllegalArgumentException malForme) {
            throw new RessourceIntrouvable("refus.application.tournee.aucune-saisie-conflit-tache",
                    "Aucune saisie en conflit pour cette tâche : {{tache}}",
                    ParametreDeRefus.texte("tache", String.valueOf(tache)));
        }
    }

    /** Le conflit lu, sa tâche, et l'état de sa visite. */
    private record Lecture(UUID tache, ConflitDeTerrain conflit, EtatDuService etat) {

        UUID occurrence() {
            return conflit.recue().operation().occurrence();
        }

        UUID fait() {
            return conflit.recue().operation().identifiantClient();
        }
    }
}
