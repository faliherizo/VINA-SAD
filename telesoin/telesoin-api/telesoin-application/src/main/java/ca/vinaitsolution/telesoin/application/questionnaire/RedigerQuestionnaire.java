package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRedactionQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.SerieDeQuestions;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotProvenanceQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.Licence;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProvenanceQuestionnaire;
import java.time.Instant;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Création et modification de questionnaires par un pilote clinique, sans programmation
 * (section 8 et 10.3 de l'avis).
 *
 * <p>Dernier morceau du « sans programmation » : les protocoles étaient déjà éditables, les
 * questionnaires ne l'étaient pas. Le régime est volontairement identique — brouillon, puis version
 * publiée immuable — pour que le pilote n'ait qu'un seul modèle mental à tenir.
 */
public class RedigerQuestionnaire {

    private final DepotRedactionQuestionnaires depot;
    private final DepotProvenanceQuestionnaires depotProvenance;
    private final ConsulterLesReferentiels referentiels;
    private final CatalogueDesSourcesDuDossier sources;
    private final Clock horloge;

    /** Sans catalogue de sources : aucune question ne peut se préremplir (critère 4.4). */
    public RedigerQuestionnaire(DepotRedactionQuestionnaires depot,
                                DepotProvenanceQuestionnaires depotProvenance,
                                ConsulterLesReferentiels referentiels, Clock horloge) {
        this(new Depots(depot, depotProvenance), referentiels, CatalogueDesSourcesDuDossier.vide(), horloge);
    }

    public RedigerQuestionnaire(Depots depots, ConsulterLesReferentiels referentiels,
                                CatalogueDesSourcesDuDossier sources, Clock horloge) {
        this.depot = depots.redaction();
        this.depotProvenance = depots.provenances();
        this.referentiels = referentiels;
        this.sources = sources;
        this.horloge = horloge;
    }

    /** Les deux dépôts de la rédaction, regroupés pour garder une signature courte. */
    public record Depots(DepotRedactionQuestionnaires redaction, DepotProvenanceQuestionnaires provenances) {
    }

    /** Question à choix unique dont les options sont tirées d'un référentiel de l'établissement. */
    public record ChampReferentiel(String codeQuestion, String libelle, String typeDeReferentiel,
                                   boolean obligatoire) {
    }

    public record CommandeProvenance(String code, Licence licence, String source,
                                     String reference) {
    }

    public record VueProvenance(String code, String licence, String libelleLicence, String source,
                                String reference, boolean droitDUsageConfirme, String confirmePar,
                                Instant confirmeA, boolean publiable) {
    }

    public record CommandeCreation(String code, String titre) {
    }

    public record CommandeRedaction(String code, String titre, List<Question> questions) {
    }

    @Journalise(ActeJournalise.CONFIGURER_QUESTIONNAIRE)
    public String creer(ContexteAutorisation contexte, CommandeCreation commande) {
        contexte.exigerPermission("questionnaires.questionnaires.configurer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);

        depot.brouillon(contexte, commande.code()).ifPresent(existant -> {
            throw new RegleMetierViolee("refus.application.questionnaire.brouillon-questionnaire-porte-deja-code",
                    "Un brouillon de questionnaire porte déjà le code « {{commande}} ».",
                    ParametreDeRefus.texte("commande", String.valueOf(commande.code())));
        });

        BrouillonQuestionnaire brouillon = BrouillonQuestionnaire.creer(commande.code(),
                contexte.etablissement(), commande.titre(), contexte.identifiantUtilisateur(),
                horloge.instant());

        depot.enregistrerBrouillon(brouillon);
        return brouillon.code();
    }

    @Journalise(ActeJournalise.CONFIGURER_QUESTIONNAIRE)
    public void enregistrer(ContexteAutorisation contexte, CommandeRedaction commande) {
        contexte.exigerPermission("questionnaires.questionnaires.configurer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);

        BrouillonQuestionnaire brouillon = charger(contexte, commande.code());
        brouillon.renommer(commande.titre());
        brouillon.definirLesQuestions(commande.questions(), contexte.identifiantUtilisateur(),
                horloge.instant());

        depot.enregistrerBrouillon(brouillon);
    }

    /**
     * Publie une version. Les réponses déjà données restent attachées à la version sous laquelle
     * elles ont été recueillies : republier ne réécrit jamais le sens d'une réponse passée.
     */
    @Journalise(ActeJournalise.CONFIGURER_QUESTIONNAIRE)
    public int publier(ContexteAutorisation contexte, String code) {
        contexte.exigerPermission("questionnaires.questionnaires.configurer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);

        // Le droit d'usage se vérifie à la publication, non à la rédaction : on peut préparer un
        // instrument pendant que la licence s'obtient, mais pas le présenter à un usager avant.
        depotProvenance.provenanceDe(contexte, code)
                .ifPresent(ProvenanceQuestionnaire::exigerPubliable);

        BrouillonQuestionnaire brouillon = charger(contexte, code);
        // Critère 4.4 : une source inconnue du catalogue laisserait le champ vide à chaque ouverture.
        sources.exigerConnues(brouillon.questions());
        int numero = depot.prochainNumeroDeVersion(contexte, code);
        VersionQuestionnaire version = brouillon.publier(numero, horloge.instant());

        depot.publier(contexte, version);
        return numero;
    }

    /**
     * Abandonne un brouillon jamais publié (US-608) : un essai ou un faux départ ne doit pas encombrer la liste des
     * questionnaires pour toujours. Dès qu'une version existe, le brouillon prépare la suivante et ne s'abandonne
     * plus : c'est le retrait daté de la version (critère 4.10) qui soustrait l'outil à l'usage.
     */
    @Journalise(ActeJournalise.CONFIGURER_QUESTIONNAIRE)
    public void abandonner(ContexteAutorisation contexte, String code) {
        contexte.exigerPermission("questionnaires.questionnaires.configurer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);

        BrouillonQuestionnaire brouillon = charger(contexte, code);
        if (!depot.versions(contexte, brouillon.code()).isEmpty()) {
            throw new RegleMetierViolee("refus.application.questionnaire.brouillon-d-un-questionnaire-publie",
                    "« {{titre}} » a déjà une version publiée : son brouillon prépare la suivante et ne s'abandonne pas. "
                            + "Retirez la version si l'outil ne doit plus servir.",
                    ParametreDeRefus.texte("titre", brouillon.titre()));
        }
        depot.abandonnerBrouillon(contexte, brouillon.code());
    }

    /** Destine le formulaire à l'usager ou à l'intervenant; la prochaine publication en hérite. */
    @Journalise(ActeJournalise.CONFIGURER_QUESTIONNAIRE)
    public void destiner(ContexteAutorisation contexte, String code, Destination destination) {
        contexte.exigerPermission("questionnaires.questionnaires.configurer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);

        BrouillonQuestionnaire brouillon = charger(contexte, code);
        brouillon.destiner(destination, contexte.identifiantUtilisateur(), horloge.instant());
        depot.enregistrerBrouillon(brouillon);
    }

    /** Référentiels dont un champ peut tirer ses options. */
    public List<String> referentielsUtilisables(ContexteAutorisation contexte) {
        contexte.exigerPermission("questionnaires.questionnaires.configurer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
        return referentiels.typesOfferts(contexte);
    }

    /**
     * Ajoute une question dont les options sont les valeurs actives d'un référentiel (DYN-07).
     *
     * <p>Les options sont <strong>copiées</strong> dans le brouillon, et la publication les fige :
     * une version publiée ne change pas quand l'administration réorganise le référentiel (FONC-T05).
     * Le code de chaque option est celui de la valeur, stable par construction (ADR-0004); une
     * valeur ajoutée depuis s'obtient en réinsérant le champ, ce qui laisse au pilote la décision
     * de publier une nouvelle version.
     */
    @Journalise(ActeJournalise.CONFIGURER_QUESTIONNAIRE)
    public int insererUnReferentiel(ContexteAutorisation contexte, String code, ChampReferentiel champ) {
        contexte.exigerPermission("questionnaires.questionnaires.configurer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);

        BrouillonQuestionnaire brouillon = charger(contexte, code);
        if (brouillon.questions().stream().anyMatch(question -> question.code().equals(champ.codeQuestion()))) {
            throw new RegleMetierViolee("refus.application.questionnaire.question-porte-deja-code",
                    "Une question porte déjà le code « {{champ}} ».",
                    ParametreDeRefus.texte("champ", String.valueOf(champ.codeQuestion())));
        }
        List<Choix> options = referentiels.options(contexte, champ.typeDeReferentiel(), null, "fr-CA").stream()
                .map(valeur -> new Choix(valeur.code(), valeur.libelleFrancais()))
                .toList();
        Question question = new Question(champ.codeQuestion(), champ.libelle(), null,
                TypeQuestion.CHOIX_UNIQUE, options, champ.obligatoire());

        List<Question> completes = new ArrayList<>(brouillon.questions());
        completes.add(question);
        brouillon.definirLesQuestions(completes, contexte.identifiantUtilisateur(), horloge.instant());
        depot.enregistrerBrouillon(brouillon);
        return options.size();
    }

    /**
     * Séries de questions prêtes à l'emploi, proposées comme point de départ.
     *
     * <p>Devant un éditeur vide, un pilote recopie le questionnaire papier du service — avec ses
     * ambiguïtés — et deux établissements produisent deux instruments que l'évaluation ne pourra pas
     * comparer. Une base commune ajustable vaut mieux qu'une page blanche, et mieux qu'un instrument
     * imposé.
     */
    public List<SerieDeQuestions> series(ContexteAutorisation contexte) {
        contexte.exigerPermission("questionnaires.questionnaires.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_ADMINISTRATION);
        return List.of(SerieDeQuestions.values());
    }

    /**
     * Types de question offerts à la rédaction. Ouverts à qui consulte les questionnaires, comme
     * les séries : la porte du transport ne filtre plus par rôle codé (DYN-09).
     */
    public List<TypeQuestion> typesDeQuestion(ContexteAutorisation contexte) {
        contexte.exigerPermission("questionnaires.questionnaires.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_ADMINISTRATION);
        return List.of(TypeQuestion.values());
    }

    /**
     * Insère une série dans un brouillon, à la suite des questions déjà présentes.
     *
     * <p>Les questions dont le code entre en collision avec l'existant sont écartées plutôt que
     * renommées : un code réattribué en silence produirait deux questions différentes portant la
     * même identité dans les extractions.
     */
    @Journalise(ActeJournalise.CONFIGURER_QUESTIONNAIRE)
    public int insererUneSerie(ContexteAutorisation contexte, String code, String codeSerie) {
        contexte.exigerPermission("questionnaires.questionnaires.configurer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);

        SerieDeQuestions serie = SerieDeQuestions.parCode(codeSerie)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.questionnaire.serie-inconnue",
                        "Série inconnue : {{codeSerie}}",
                        ParametreDeRefus.texte("codeSerie", String.valueOf(codeSerie))));

        BrouillonQuestionnaire brouillon = charger(contexte, code);
        Set<String> dejaPresents = brouillon.questions().stream()
                .map(Question::code).collect(Collectors.toSet());

        List<Question> ajoutees = serie.questions().stream()
                .filter(question -> !dejaPresents.contains(question.code()))
                .toList();

        List<Question> completes = new ArrayList<>(brouillon.questions());
        completes.addAll(ajoutees);
        brouillon.definirLesQuestions(completes, contexte.identifiantUtilisateur(), horloge.instant());

        depot.enregistrerBrouillon(brouillon);
        return ajoutees.size();
    }

    /**
     * Déclare d'où vient un questionnaire et sous quel régime de droits.
     *
     * <p>Déclarer n'est pas confirmer : on peut consigner qu'un instrument est sous licence sans
     * en détenir encore le droit. C'est même l'état normal pendant qu'on l'obtient.
     */
    @Journalise(ActeJournalise.CONFIGURER_QUESTIONNAIRE)
    public VueProvenance declarerLaProvenance(ContexteAutorisation contexte,
                                              CommandeProvenance commande) {
        contexte.exigerPermission("questionnaires.questionnaires.configurer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
        charger(contexte, commande.code());

        // La confirmation existante est conservée : redéclarer la source d'un instrument dont le
        // droit est acquis ne doit pas le rendre impubliable au passage.
        ProvenanceQuestionnaire existante = depotProvenance
                .provenanceDe(contexte, commande.code()).orElse(null);

        ProvenanceQuestionnaire provenance = new ProvenanceQuestionnaire(commande.code(),
                contexte.etablissement(), commande.licence(), commande.source(),
                commande.reference(),
                existante == null ? null : existante.confirmePar(),
                existante == null ? null : existante.confirmeA());

        depotProvenance.enregistrer(provenance);
        return versVue(provenance);
    }

    /** Confirme le droit d'usage d'un instrument sous licence, en l'imputant à qui l'a vérifié. */
    @Journalise(ActeJournalise.CONFIGURER_QUESTIONNAIRE)
    public VueProvenance confirmerLeDroitDUsage(ContexteAutorisation contexte, String code) {
        contexte.exigerPermission("questionnaires.questionnaires.configurer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);

        ProvenanceQuestionnaire provenance = depotProvenance.provenanceDe(contexte, code)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.questionnaire.aucune-provenance-declaree-declarez-avant-confirmer-droit",
                        "Aucune provenance déclarée pour « {{code}} » : déclarez-la avant de confirmer un droit d'usage.",
                        ParametreDeRefus.texte("code", String.valueOf(code))));

        ProvenanceQuestionnaire confirmee = provenance.confirmerLeDroitDUsage(
                contexte.identifiantUtilisateur(), horloge.instant());
        depotProvenance.enregistrer(confirmee);
        return versVue(confirmee);
    }

    /** Retire la confirmation — un droit expire, et l'instrument redevient impubliable. */
    @Journalise(ActeJournalise.CONFIGURER_QUESTIONNAIRE)
    public VueProvenance retirerLeDroitDUsage(ContexteAutorisation contexte, String code) {
        contexte.exigerPermission("questionnaires.questionnaires.configurer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);

        ProvenanceQuestionnaire provenance = depotProvenance.provenanceDe(contexte, code)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.questionnaire.provenance-introuvable",
                        "Provenance introuvable : {{code}}",
                        ParametreDeRefus.texte("code", String.valueOf(code))));

        ProvenanceQuestionnaire retiree = provenance.retirerLeDroitDUsage();
        depotProvenance.enregistrer(retiree);
        return versVue(retiree);
    }

    /**
     * Provenances déclarées.
     *
     * <p>Lisible par l'intervenante : c'est elle qui présente l'instrument à l'usager, et savoir
     * s'il s'agit d'une échelle validée ou d'un questionnaire maison change la façon d'en lire les
     * réponses.
     */
    public List<VueProvenance> provenances(ContexteAutorisation contexte) {
        contexte.exigerPermission("questionnaires.questionnaires.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_ADMINISTRATION);
        return depotProvenance.toutes(contexte).stream().map(RedigerQuestionnaire::versVue).toList();
    }

    private static VueProvenance versVue(ProvenanceQuestionnaire provenance) {
        return new VueProvenance(
                provenance.code(),
                provenance.licence().name(),
                provenance.licence().libelle(),
                provenance.sourceEventuelle().orElse(null),
                provenance.referenceEventuelle().orElse(null),
                provenance.droitDUsageConfirme(),
                provenance.confirmePar(),
                provenance.confirmeA(),
                provenance.estPubliable());
    }

    public BrouillonQuestionnaire consulter(ContexteAutorisation contexte, String code) {
        contexte.exigerPermission("questionnaires.questionnaires.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_ADMINISTRATION);
        return charger(contexte, code);
    }

    public Page<BrouillonQuestionnaire> lister(ContexteAutorisation contexte, Pagination pagination) {
        contexte.exigerPermission("questionnaires.questionnaires.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_ADMINISTRATION);
        return depot.brouillons(contexte, pagination);
    }

    public List<VersionQuestionnaire> versions(ContexteAutorisation contexte, String code) {
        contexte.exigerPermission("questionnaires.questionnaires.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_ADMINISTRATION);
        return depot.versions(contexte, code);
    }

    private BrouillonQuestionnaire charger(ContexteAutorisation contexte, String code) {
        return depot.brouillon(contexte, code).orElseThrow(() ->
                new RessourceIntrouvable("refus.application.questionnaire.questionnaire-introuvable",
                        "Questionnaire introuvable : {{code}}",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
    }
}
