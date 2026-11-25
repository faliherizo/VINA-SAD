package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.application.chronologie.LectureDUneRubrique;
import ca.vinaitsolution.telesoin.domain.chronologie.ComplementDElement;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.ModificationDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.Signalement;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLHistorique;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLaChronologie;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.questionnaire.CorrectionDeFiche;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotCorrectionsDeFiches;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les fiches de formulaire remplies par les intervenants dans la chronologie et l'historique du dossier
 * (critères 3.4, 3.6 et 4.6 du Devis, ADR-0042), sous les droits de leur propre lecture
 * ({@link RemplirUnFormulaire#fiches}) : la permission de remplir les formulaires.
 *
 * <p>Chaque fiche se lit avec la version qui l'a recueillie — titre et libellés d'alors. Une fiche corrigée
 * reste lisible, signalée « corrigée depuis »; sa correction la désigne, avec son motif. Les réponses de
 * l'usager à ses propres questionnaires n'en sont pas : elles restent au dossier de télésuivi.
 */
public class FichesAuDossier implements SourceDeLaChronologie, SourceDeLHistorique {

    static final int FICHES_LUES = 200;
    private static final RubriqueDuDossier RUBRIQUE = RubriqueDuDossier.FICHE_DE_FORMULAIRE;

    private final DepotQuestionnaires formulaires;
    private final DepotCorrectionsDeFiches corrections;

    public FichesAuDossier(DepotQuestionnaires formulaires, DepotCorrectionsDeFiches corrections) {
        this.formulaires = formulaires;
        this.corrections = corrections;
    }

    @Override
    public CleDeModule module() {
        return new CleDeModule("questionnaires");
    }

    @Override
    public Set<RubriqueDuDossier> rubriques() {
        return Set.of(RUBRIQUE);
    }

    @Override
    public boolean estLisible(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.estLisible(() -> exigerLaLecture(contexte));
    }

    @Override
    public List<ElementDeChronologie> elements(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return elements(contexte, usager, FICHES_LUES);
    }

    /** Toutes les fiches : l'export du dossier n'a pas de plafond (ADR-0113). */
    @Override
    public List<ElementDeChronologie> tousLesElements(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return elements(contexte, usager, Integer.MAX_VALUE);
    }

    private List<ElementDeChronologie> elements(ContexteAutorisation contexte, IdentifiantUsager usager, int limite) {
        return LectureDUneRubrique.siLisible(() -> exigerLaLecture(contexte), () -> {
            List<CorrectionDeFiche> lues = corrections.correctionsDe(contexte, usager);
            Map<UUID, CorrectionDeFiche> parCorrective = lues.stream()
                    .collect(Collectors.toMap(CorrectionDeFiche::ficheCorrective, Function.identity()));
            Set<UUID> corrigees = lues.stream().map(CorrectionDeFiche::ficheCorrigee).collect(Collectors.toSet());
            return fiches(contexte, usager, limite).stream()
                    .map(fiche -> element(fiche, Optional.ofNullable(parCorrective.get(fiche.reponse().identifiant())),
                            corrigees.contains(fiche.reponse().identifiant())))
                    .toList();
        });
    }

    @Override
    public List<ModificationDuDossier> modifications(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.siLisible(() -> exigerLaLecture(contexte), () -> {
            Map<UUID, String> titres = fiches(contexte, usager, FICHES_LUES).stream()
                    .collect(Collectors.toMap(fiche -> fiche.reponse().identifiant(), fiche -> fiche.version().titre()));
            return corrections.correctionsDe(contexte, usager).stream()
                    .filter(correction -> titres.containsKey(correction.ficheCorrective()))
                    .map(correction -> new ModificationDuDossier(
                            new ElementDeChronologie.Reference(correction.identifiant().toString(), RUBRIQUE),
                            new ModificationDuDossier.Description("Fiche « " + titres.get(correction.ficheCorrective())
                                    + " »", List.of("Corrigée par une fiche nouvelle", "Motif : " + motif(correction))),
                            correction.auteur(), correction.consigneeA()))
                    .toList();
        });
    }

    private static void exigerLaLecture(ContexteAutorisation contexte) {
        contexte.exigerPermission("questionnaires.formulaires.remplir", Role.ROLE_TS_INTERVENANT);
    }

    /** Les fiches de l'intervenant, chacune avec sa version; les réponses de l'usager sont écartées. */
    private List<Fiche> fiches(ContexteAutorisation contexte, IdentifiantUsager usager, int limite) {
        return formulaires.reponsesDe(contexte, usager, limite).stream()
                .map(reponse -> formulaires.version(contexte.etablissement(), reponse.codeQuestionnaire(),
                                reponse.numeroVersion())
                        .filter(version -> version.destination() == Destination.INTERVENANT)
                        .map(version -> new Fiche(reponse, version)))
                .flatMap(Optional::stream)
                .toList();
    }

    private static ElementDeChronologie element(Fiche fiche, Optional<CorrectionDeFiche> corrige, boolean corrigee) {
        ReponseQuestionnaire reponse = fiche.reponse();
        ElementDeChronologie element = ElementDeChronologie.de(
                new ElementDeChronologie.Reference(reponse.identifiant().toString(), RUBRIQUE),
                new ElementDeChronologie.Contenu(fiche.version().titre(), fiche.detail()),
                new ElementDeChronologie.Imputation(reponse.auteur(), Optional.empty(), reponse.repondueA(),
                        reponse.repondueA()));
        if (corrigee) {
            element = element.signale(Signalement.CORRIGEE);
        }
        if (corrige.isPresent()) {
            CorrectionDeFiche correction = corrige.get();
            element = element.signale(Signalement.CORRECTION).lie(correction.ficheCorrigee().toString())
                    .complete(new ComplementDElement("Motif de la correction", motif(correction),
                            correction.auteur(), correction.consigneeA()));
        }
        return element;
    }

    private static String motif(CorrectionDeFiche correction) {
        return correction.motif() == null ? "aucun motif consigné" : correction.motif();
    }

    /** Une fiche et la version qui l'a recueillie. */
    private record Fiche(ReponseQuestionnaire reponse, VersionQuestionnaire version) {

        /** Chaque réponse sous le libellé de sa question, dans l'ordre où elles ont été posées. */
        String detail() {
            return version.questionsPosees(reponse.reponses()).stream()
                    .filter(question -> reponse.reponses().containsKey(question.code()))
                    .map(question -> question.libelle() + " : " + reponse.reponses().get(question.code()))
                    .collect(Collectors.joining("\n"));
        }
    }
}
