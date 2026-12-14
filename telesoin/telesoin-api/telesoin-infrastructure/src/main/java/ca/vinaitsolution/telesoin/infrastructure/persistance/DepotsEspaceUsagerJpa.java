package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.questionnaire.ConditionAffichage;
import ca.vinaitsolution.telesoin.domain.questionnaire.RegleReponse;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import java.time.Instant;
import java.util.HashMap;
import java.time.Duration;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateurs de persistance de l'espace usager : consentements et questionnaires. */
public final class DepotsEspaceUsagerJpa {

    private DepotsEspaceUsagerJpa() {
    }

    @Repository
    public static class Consentements implements DepotConsentements {

        private final Repositories.ConsentementRepository repository;

        public Consentements(Repositories.ConsentementRepository repository) {
            this.repository = repository;
        }

        @Override
        @Transactional
        public void enregistrer(Consentement consentement) {
            repository.save(versJpa(consentement));
        }

        @Override
        @Transactional(readOnly = true)
        public Optional<Consentement> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return repository.findByIdAndEtablissement(identifiant, contexte.etablissement().code())
                    .map(DepotsEspaceUsagerJpa::versDomaine);
        }

        @Override
        @Transactional(readOnly = true)
        public List<Consentement> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return repository
                    .findByUsagerIdAndEtablissementOrderByAccordeADesc(
                            usager.valeur(), contexte.etablissement().code())
                    .stream().map(DepotsEspaceUsagerJpa::versDomaine).toList();
        }

        /**
         * Lecture par bénéficiaire, sans contexte d'établissement : c'est elle qui <em>établit</em>
         * le droit d'accès du tiers, elle ne peut donc pas le présupposer. Le domaine vérifie
         * ensuite que l'établissement du consentement correspond à celui du contexte.
         */
        @Override
        @Transactional(readOnly = true)
        public List<Consentement> dontBeneficie(String beneficiaire) {
            return repository.findByBeneficiaire(beneficiaire).stream()
                    .map(DepotsEspaceUsagerJpa::versDomaine).toList();
        }
    }

    @Repository
    public static class Questionnaires implements DepotQuestionnaires {

        private final Repositories.QuestionnaireRepository questionnaires;
        private final Repositories.QuestionnaireProtocoleRepository rattachements;
        private final Repositories.ReponseQuestionnaireRepository reponses;
        private final DepotRetraitsDeVersionsJpa retraits;

        public Questionnaires(Repositories.QuestionnaireRepository questionnaires,
                              Repositories.QuestionnaireProtocoleRepository rattachements,
                              Repositories.ReponseQuestionnaireRepository reponses,
                              DepotRetraitsDeVersionsJpa retraits) {
            this.questionnaires = questionnaires;
            this.rattachements = rattachements;
            this.reponses = reponses;
            this.retraits = retraits;
        }

        @Override
        @Transactional(readOnly = true)
        public Optional<VersionQuestionnaire> versionEnVigueur(IdentifiantEtablissement etablissement,
                                                               String codeQuestionnaire, Instant aLaDate) {
            // Critère 4.10 : la version en vigueur retirée retire l'outil, sans faire revivre une version
            // antérieure; une version plus récente, publiée depuis, le rend de nouveau disponible.
            return questionnaires.versionsAvant(etablissement.code(), codeQuestionnaire, aLaDate, Limit.of(1))
                    .stream().findFirst()
                    .filter(version -> !retraits.estRetiree(etablissement, version.getCode(),
                            version.getNumeroVersion(), aLaDate))
                    .map(DepotsEspaceUsagerJpa::versDomaine);
        }

        @Override
        @Transactional(readOnly = true)
        public Optional<VersionQuestionnaire> version(IdentifiantEtablissement etablissement,
                                                      String codeQuestionnaire, int numeroVersion) {
            return questionnaires.parNumero(etablissement.code(), codeQuestionnaire, numeroVersion, Limit.of(1))
                    .stream().findFirst().map(DepotsEspaceUsagerJpa::versDomaine);
        }

        @Override
        @Transactional(readOnly = true)
        public List<VersionQuestionnaire> pourProtocole(IdentifiantEtablissement etablissement,
                                                        VersionDeProtocole protocole, Instant aLaDate) {
            return rattachements
                    .findByCodeProtocoleAndVersionProtocole(protocole.code(), protocole.numero())
                    .stream()
                    .map(rattachement -> versionEnVigueur(etablissement, rattachement.getCodeQuestionnaire(), aLaDate))
                    .flatMap(Optional::stream)
                    .toList();
        }

        /**
         * La destination se lit sur la version <em>en vigueur</em> de chaque code : une version
         * antérieure destinée ailleurs ne doit pas faire proposer le formulaire.
         */
        @Override
        @Transactional(readOnly = true)
        public List<VersionQuestionnaire> enVigueurPour(IdentifiantEtablissement etablissement,
                                                        Destination destination, Instant aLaDate) {
            java.util.Map<String, QuestionnaireJpa> enVigueur = new java.util.LinkedHashMap<>();
            questionnaires.visiblesAvant(etablissement.code(), aLaDate)
                    .forEach(version -> enVigueur.putIfAbsent(version.getCode(), version));
            return enVigueur.values().stream()
                    .filter(version -> version.getDestination() == destination)
                    .filter(version -> !retraits.estRetiree(etablissement, version.getCode(),
                            version.getNumeroVersion(), aLaDate))
                    .map(DepotsEspaceUsagerJpa::versDomaine)
                    .toList();
        }

        @Override
        @Transactional
        public void enregistrerReponse(ReponseQuestionnaire reponse) {
            reponses.save(versJpa(reponse));
        }

        @Override
        @Transactional(readOnly = true)
        public List<ReponseQuestionnaire> reponsesDe(ContexteAutorisation contexte,
                                                     IdentifiantUsager usager, int limite) {
            return reponses.findByUsagerIdAndEtablissementOrderByRepondueADesc(
                            usager.valeur(), contexte.etablissement().code(), Limit.of(limite))
                    .stream().map(DepotsEspaceUsagerJpa::versDomaine).toList();
        }

        @Override
        @Transactional(readOnly = true)
        public java.util.Optional<ReponseQuestionnaire> reponse(ContexteAutorisation contexte,
                                                               java.util.UUID identifiant) {
            return reponses.findById(identifiant)
                    .filter(entite -> entite.getEtablissement().equals(contexte.etablissement().code()))
                    .map(DepotsEspaceUsagerJpa::versDomaine);
        }
    }

    // ------------------------------------------------------------------ Traductions

    static ConsentementJpa versJpa(Consentement consentement) {
        ConsentementJpa entite = new ConsentementJpa();
        entite.setId(consentement.identifiant());
        entite.setUsagerId(consentement.usager().valeur());
        entite.setEtablissement(consentement.etablissement().code());
        entite.setBeneficiaire(consentement.beneficiaire());
        entite.setTypeBeneficiaireValeurId(consentement.typeBeneficiaire().valeur());
        entite.setConsultationMesures(consentement.portee().consultationMesures());
        entite.setSaisieMesures(consentement.portee().saisieMesures());
        entite.setReceptionNotifications(consentement.portee().receptionNotifications());
        entite.setRepresentation(consentement.portee().representation());
        entite.setAccordeA(consentement.accordeA());
        entite.setRecueilliPar(consentement.recueilliPar());
        entite.setRevoqueA(consentement.revoqueA().orElse(null));
        entite.setMotifRevocation(consentement.motifRevocation().orElse(null));
        return entite;
    }

    static Consentement versDomaine(ConsentementJpa entite) {
        return Consentement.reconstituer(
                entite.getId(),
                new IdentifiantUsager(entite.getUsagerId()),
                new IdentifiantEtablissement(entite.getEtablissement()),
                new Consentement.Beneficiaire(entite.getBeneficiaire(),
                        new IdentifiantValeur(entite.getTypeBeneficiaireValeurId()),
                        new PorteeConsentement(entite.isConsultationMesures(), entite.isSaisieMesures(),
                                entite.isReceptionNotifications(), entite.isRepresentation())),
                new Consentement.Octroi(entite.getAccordeA(), entite.getRecueilliPar(),
                        entite.getRevoqueA(), entite.getMotifRevocation()));
    }

    static VersionQuestionnaire versDomaine(QuestionnaireJpa entite) {
        // Lot A3 : une version du moteur d'origine n'a pas de définition enrichie et se relit à l'identique.
        DefinitionEnrichieJson.Lue enrichie = DefinitionEnrichieJson.lire(entite.getEnrichissement());
        List<Question> questions = entite.getQuestions().stream()
                .map(question -> new Question(question.getCode(), question.getLibelle(),
                        question.getAide(), question.getType(),
                        question.getChoix().stream()
                                .map(choix -> new Choix(choix.getCode(), choix.getLibelle()))
                                .toList(),
                        question.isObligatoire(),
                        conditionDe(question), enrichie.proprietesDe(question.getCode())))
                .toList();

        List<RegleReponse> regles = entite.getRegles().stream()
                .map(regle -> new RegleReponse(regle.getCode(), regle.getCodeQuestion(),
                        codes(regle.getValeurs()), regle.getConsigne(),
                        Duration.ofMinutes(regle.getDelaiMinutes())))
                .toList();

        return new VersionQuestionnaire(entite.getCode(), entite.getNumeroVersion(), entite.getTitre(),
                questions, regles, entite.getEntreeEnVigueur(), entite.getDestination(),
                enrichie.sections(), enrichie.validations(), enrichie.applicabilite());
    }

    private static ConditionAffichage conditionDe(QuestionnaireJpa.QuestionJpa question) {
        String source = question.getConditionQuestion();
        if (source == null || source.isBlank()) {
            return null;
        }
        return new ConditionAffichage(source, codes(question.getConditionValeurs()));
    }

    /** Codes stockés séparés par des virgules — ils ne contiennent ni virgule ni espace. */
    private static Set<String> codes(String valeurs) {
        if (valeurs == null || valeurs.isBlank()) {
            return Set.of();
        }
        return new LinkedHashSet<>(Arrays.stream(valeurs.split(",")).map(String::trim)
                .filter(valeur -> !valeur.isEmpty()).toList());
    }

    static ReponseQuestionnaireJpa versJpa(ReponseQuestionnaire reponse) {
        ReponseQuestionnaireJpa entite = new ReponseQuestionnaireJpa();
        entite.setId(reponse.identifiant());
        entite.setUsagerId(reponse.usager().valeur());
        entite.setEtablissement(reponse.etablissement().code());
        entite.setCodeQuestionnaire(reponse.codeQuestionnaire());
        entite.setNumeroVersion(reponse.numeroVersion());
        entite.setRepondueA(reponse.repondueA());
        entite.setAuteur(reponse.auteur());
        entite.setModeCollecte(reponse.modeCollecte());
        entite.setReponses(new HashMap<>(reponse.reponses()));
        return entite;
    }

    static ReponseQuestionnaire versDomaine(ReponseQuestionnaireJpa entite) {
        return new ReponseQuestionnaire(
                entite.getId(),
                new IdentifiantUsager(entite.getUsagerId()),
                new IdentifiantEtablissement(entite.getEtablissement()),
                entite.getCodeQuestionnaire(),
                entite.getNumeroVersion(),
                entite.getRepondueA(),
                entite.getAuteur(),
                entite.getModeCollecte(),
                Map.copyOf(entite.getReponses()));
    }
}
