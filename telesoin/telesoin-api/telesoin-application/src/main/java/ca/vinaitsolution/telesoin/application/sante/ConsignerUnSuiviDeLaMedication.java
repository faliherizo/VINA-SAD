package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.tache.GererLesTaches;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Consigner le suivi infirmier de la médication (addenda 1, Q40; critères 4.1 et 3.2; ADR-0176) : l'adhésion observée
 * à la prise, les effets secondaires, la réaction ou l'allergie observée, l'intervention qui en découle — et, s'il y a
 * lieu, ses suites dans les autres volets du dossier :
 *
 * <ul>
 *   <li>une réaction observée <strong>versée au volet allergique</strong>, par le volet lui-même
 *       ({@link TenirLesAllergies#verserUneReactionObservee}) : une allergie déjà connue de la même substance est
 *       reprise telle quelle, jamais écrasée;</li>
 *   <li>une <strong>tâche de la prise en charge</strong> ({@link GererLesTaches}), d'origine
 *       {@link OrigineTache#MEDICATION}, dont le fait déclencheur est l'observation.</li>
 * </ul>
 *
 * <p>L'observation, l'allergie et la tâche s'écrivent dans une seule transaction : un refus de l'une n'en laisse
 * aucune. Chaque suite reste soumise à ses propres droits — volet allergique, gestion des tâches.
 *
 * <p><strong>Champ d'exercice</strong> (critère 4.1) : consigner le suivi, ou son addendum, exige qu'un champ
 * d'exercice de l'intervenant ouvre la règle de l'établissement ({@link NatureDeConsignation#SUIVI_DE_LA_MEDICATION}),
 * s'il en a défini une.
 */
public class ConsignerUnSuiviDeLaMedication {

    static final String CONSIGNER = "dossier-sante.dossier.consigner";

    private final SourcesDuSuiviDeLaMedication sources;
    private final LectureDuSuiviDeLaMedication lecture;
    private final Suites suites;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    /**
     * Les volets où le suivi verse ses suites, la règle de consignation et la transaction qui les réunit. La
     * transaction est un simple {@code Consumer<Runnable>} : le port {@code TransactionUnique} appartient à la
     * planification, que le dossier de santé ne requiert pas (ADR-0135, {@code ModulesDeclaresArchitectureTest}).
     *
     * @param allergies le volet allergique, qui décide de ce qu'on y verse
     * @param taches    les tâches de la prise en charge
     */
    public record Suites(ReglesDeConsignation regles, TenirLesAllergies allergies, GererLesTaches taches,
                         Consumer<Runnable> transaction) {
    }

    /** L'horloge et les identifiants sont injectés pour des essais déterministes. */
    public ConsignerUnSuiviDeLaMedication(SourcesDuSuiviDeLaMedication sources, Suites suites, Clock horloge,
                                          Supplier<UUID> identifiants) {
        this.sources = sources;
        this.lecture = new LectureDuSuiviDeLaMedication(sources);
        this.suites = suites;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /**
     * Un suivi à consigner.
     *
     * @param medicament la ligne du profil observée; la médication entière si absente
     * @param adhesion   l'adhésion observée (référentiel {@code adhesion-a-la-medication})
     * @param allergie   la réaction à verser au volet allergique, facultative
     * @param suite      la tâche à ouvrir, facultative
     * @param correction l'observation corrigée et le motif, pour un addendum
     */
    public record CommandeSuivi(UUID medicament, Instant observeeA, UUID adhesion, String effetsSecondaires,
                                String reaction, String intervention, AllergieAVerser allergie, SuiteAOuvrir suite,
                                Correction correction) {
    }

    /** La substance à laquelle la personne a réagi, sa catégorie et sa criticité, pour le volet allergique. */
    public record AllergieAVerser(String substance, UUID categorie, UUID criticite) {
    }

    /** La tâche qui assure la suite : ce qu'il faut faire, et pour quand. */
    public record SuiteAOuvrir(String libelle, Instant echeance) {
    }

    /** L'observation qu'un addendum corrige, et pourquoi. */
    public record Correction(UUID corrige, String motif) {
    }

    @Journalise(ActeJournalise.CONSIGNER_UN_SUIVI_DE_LA_MEDICATION)
    public VueDuSuiviDeLaMedication consigner(ContexteAutorisation contexte, IdentifiantUsager usager,
                                              CommandeSuivi commande) {
        contexte.exigerPermission(CONSIGNER, Role.ROLE_TS_INTERVENANT);
        suites.regles().exigerOuverte(contexte, NatureDeConsignation.SUIVI_DE_LA_MEDICATION,
                NatureDeConsignation.REFERENCE_DU_VOLET);
        UsagerInscrit inscrit = sources.portee().exigerLEcriture(contexte, CONSIGNER, usager);
        if (commande == null) {
            throw new RegleMetierViolee("refus.application.sante.inscrivez-le-suivi-de-la-medication",
                    "Inscrivez le suivi : l'heure de l'observation et l'adhésion à la prise.");
        }
        ObservationDeLaMedication observation = observation(contexte, inscrit, commande);
        observation.addendum().ifPresent(addendum -> lecture.observations(contexte, usager)
                .exigerCorrigeable(addendum.corrige()));
        suites.transaction().accept(() -> {
            Optional<UUID> allergie = Optional.ofNullable(commande.allergie())
                    .map(aVerser -> verser(contexte, usager, observation, aVerser));
            Optional<UUID> tache = Optional.ofNullable(commande.suite())
                    .map(suite -> ouvrir(contexte, usager, observation, suite));
            sources.observations().consigner(observation.avecLesSuites(
                    new ObservationDeLaMedication.Suites(allergie, tache)));
        });
        return lecture.vue(contexte, usager);
    }

    private ObservationDeLaMedication observation(ContexteAutorisation contexte, UsagerInscrit inscrit,
                                                  CommandeSuivi commande) {
        Optional<UUID> medicament = Optional.ofNullable(commande.medicament())
                .map(choisi -> lecture.exigerLeMedicament(contexte, inscrit.usager(), choisi).identifiant());
        ValeurDeReferentiel adhesion = sources.referentiels().exigerActive(contexte.etablissement(),
                ObservationDeLaMedication.REFERENTIEL_DE_L_ADHESION, commande.adhesion());
        Optional<Correction> correction = Optional.ofNullable(commande.correction());
        return new ObservationDeLaMedication(identifiants.get(),
                new ObservationDeLaMedication.Sujet(inscrit.usager(), inscrit.etablissement(), medicament),
                new ObservationDeLaMedication.Constat(commande.observeeA(), adhesion.id(),
                        Optional.ofNullable(commande.effetsSecondaires()), Optional.ofNullable(commande.reaction()),
                        Optional.ofNullable(commande.intervention())),
                ObservationDeLaMedication.Suites.AUCUNE,
                new ObservationDeLaMedication.Consignation(contexte.identifiantUtilisateur(), horloge.instant()),
                LectureDuSuiviDeLaMedication.addendum(correction.map(Correction::corrige).orElse(null),
                        correction.map(Correction::motif).orElse(null)))
                .exigerUneInterventionSiEcart(adhesion);
    }

    private UUID verser(ContexteAutorisation contexte, IdentifiantUsager usager, ObservationDeLaMedication observation,
                        AllergieAVerser aVerser) {
        return suites.allergies().verserUneReactionObservee(contexte, new TenirLesAllergies.Consignation(usager,
                aVerser.substance(), aVerser.categorie(), aVerser.criticite(), observation.reactionAVerser()));
    }

    private UUID ouvrir(ContexteAutorisation contexte, IdentifiantUsager usager, ObservationDeLaMedication observation,
                        SuiteAOuvrir suite) {
        return UUID.fromString(suites.taches().ouvrir(contexte, new GererLesTaches.CommandeOuverture(usager,
                suite.libelle(), suite.echeance(), null, OrigineTache.MEDICATION, observation.identifiant())));
    }
}
