package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.ConcordanceDesCalculs;
import ca.vinaitsolution.telesoin.domain.questionnaire.ConcordanceDuDossier;
import ca.vinaitsolution.telesoin.domain.questionnaire.CorrectionDeFiche;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotCorrectionsDeFiches;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.ValeurDuDossierEmportee;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Formulaires de l'intervenant : évaluations, grilles, notes structurées (DYN-07).
 *
 * <p>Même moteur que les questionnaires de l'usager — mêmes types de question, mêmes conditions
 * d'affichage, même version publiée immuable — et non un second : un formulaire se conçoit sans
 * programmation dans l'éditeur existant, puis se destine à l'intervenant. La saisie référence la
 * version présentée (FONC-T05); republier ne change jamais le sens d'une fiche déjà remplie.
 *
 * <p><strong>Champ d'exercice et corrections</strong> (Devis 4.1, 4.6, 4.7; ADR-0039). La règle du
 * formulaire dit quels champs d'exercice peuvent le remplir et le corriger, et si la correction exige un
 * motif. Une fiche se corrige par une fiche nouvelle, liée à l'originale, qui reste lisible.
 */
public class RemplirUnFormulaire {

    private static final int FICHES_MAXIMUM = 200;
    private static final String REMPLIR = "questionnaires.formulaires.remplir";

    private final DepotQuestionnaires depot;
    private final DepotUsagers usagers;
    private final SituationsDeSaisie situations;
    private final CalendrierDesEtablissements calendrier;
    private final CatalogueDesSourcesDuDossier dossier;
    private final Consignation consignation;
    private final Clock horloge;

    /**
     * Où le cas d'utilisation lit les formulaires, l'usager et sa situation.
     *
     * @param calendrier jour de l'établissement, en son fuseau, que lit {@code aujourdhui()} à la correction
     * @param dossier    les sources du dossier, relues au rejeu d'une saisie hors ligne qui a repris une valeur emportée
     *                   (ADR-0143)
     */
    public record Sources(DepotQuestionnaires formulaires, DepotUsagers usagers, SituationsDeSaisie situations,
                          CalendrierDesEtablissements calendrier, CatalogueDesSourcesDuDossier dossier) {

        /** Sans source du dossier : aucune question ne s'y préremplit. */
        public Sources(DepotQuestionnaires formulaires, DepotUsagers usagers, SituationsDeSaisie situations,
                       CalendrierDesEtablissements calendrier) {
            this(formulaires, usagers, situations, calendrier, CatalogueDesSourcesDuDossier.vide());
        }
    }

    /** Les règles de consignation de l'établissement, et le registre des corrections de fiches. */
    public record Consignation(ReglesDeConsignation regles, DepotCorrectionsDeFiches corrections) {
    }

    public RemplirUnFormulaire(Sources sources, Consignation consignation, Clock horloge) {
        this.depot = sources.formulaires();
        this.usagers = sources.usagers();
        this.situations = sources.situations();
        this.calendrier = sources.calendrier();
        this.dossier = sources.dossier();
        this.consignation = consignation;
        this.horloge = horloge;
    }

    /** @param horsLigne la version emportée et l'instant de la saisie, si elle a été faite hors ligne (ADR-0118) */
    public record Commande(IdentifiantUsager usager, String codeFormulaire, Map<String, String> reponses,
                           HorsLigne horsLigne) {

        /** Une fiche remplie en ligne, sur la version en vigueur maintenant. */
        public Commande(IdentifiantUsager usager, String codeFormulaire, Map<String, String> reponses) {
            this(usager, codeFormulaire, reponses, null);
        }
    }

    /**
     * Une fiche remplie hors ligne : sur quelle version, et quand.
     *
     * @param dossier les valeurs du dossier emportées que la saisie a reprises, par code de question (ADR-0143)
     */
    public record HorsLigne(int numeroVersion, Instant rempliA, Map<String, ValeurDuDossierEmportee> dossier) {

        public HorsLigne {
            dossier = dossier == null ? Map.of() : Map.copyOf(dossier);
        }

        /** Sans valeur du dossier reprise. */
        public HorsLigne(int numeroVersion, Instant rempliA) {
            this(numeroVersion, rempliA, Map.of());
        }
    }

    /** La fiche à corriger, les réponses qui la remplacent, et pourquoi (Devis 4.7). */
    public record Correction(IdentifiantUsager usager, UUID fiche, Map<String, String> reponses, String motif) {
    }

    /**
     * Une fiche remplie, lue avec la version qui l'a recueillie — titre et libellés d'alors.
     *
     * @param ficheCorrigee          la fiche que celle-ci corrige; absente d'une fiche originale
     * @param motifCorrection        pourquoi elle corrige; absent si la règle le rendait facultatif
     * @param corrigeePar            la fiche la plus récente qui corrige celle-ci; absente si aucune
     * @param motifDeCorrectionExige la règle du formulaire exige-t-elle un motif de correction
     */
    public record VueFiche(UUID identifiant, String codeFormulaire, int numeroVersion, String titre,
                           Instant rempliA, String auteur, Map<String, String> reponses, UUID ficheCorrigee,
                           String motifCorrection, UUID corrigeePar, boolean motifDeCorrectionExige) {
    }

    /** Formulaires en vigueur que l'intervenant peut remplir, selon ses champs d'exercice (Devis 4.1). */
    public List<VersionQuestionnaire> offerts(ContexteAutorisation contexte) {
        contexte.exigerPermission(REMPLIR, Role.ROLE_TS_INTERVENANT);
        return depot.enVigueurPour(contexte.etablissement(), Destination.INTERVENANT, horloge.instant()).stream()
                .filter(version -> consignation.regles().estOuverte(contexte, NatureDeConsignation.FICHE_DE_FORMULAIRE,
                        version.code()))
                .toList();
    }

    @Journalise(ActeJournalise.REMPLIR_UN_FORMULAIRE)
    public UUID remplir(ContexteAutorisation contexte, Commande commande) {
        contexte.exigerPermission(REMPLIR, Role.ROLE_TS_INTERVENANT);
        exigerUsager(contexte, commande.usager());
        Instant rempliA = rempliA(commande);

        VersionQuestionnaire version = depot
                .versionEnVigueur(contexte.etablissement(), commande.codeFormulaire(), rempliA)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.questionnaire.formulaire-introuvable",
                        "Formulaire introuvable : {{commande}}",
                        ParametreDeRefus.texte("commande", String.valueOf(commande.codeFormulaire()))));
        if (commande.horsLigne() != null && commande.horsLigne().numeroVersion() != version.numeroVersion()) {
            throw new RegleMetierViolee("refus.application.questionnaire.ete-rempli-hors-ligne-version-qui-etait",
                    "« {{version}} » a été rempli hors ligne sur la version {{commande}}, qui n'était plus en vigueur : reprenez-le sur la version {{version2}}.",
                    ParametreDeRefus.texte("version", String.valueOf(version.titre())),
                    ParametreDeRefus.texte("commande", String.valueOf(commande.horsLigne().numeroVersion())),
                    ParametreDeRefus.texte("version2", String.valueOf(version.numeroVersion())));
        }
        version.exigerDestination(Destination.INTERVENANT);
        consignation.regles().exigerOuverte(contexte, NatureDeConsignation.FICHE_DE_FORMULAIRE, version.code());
        // Critère 4.9 : la règle d'applicabilité est revérifiée ici aussi, pour qu'un formulaire hors
        // de son champ ne se remplisse pas en appelant directement cette adresse.
        if (!version.applicabilite().estApplicableA(situations.situation(contexte, commande.usager(), null))) {
            throw new RegleMetierViolee("refus.application.questionnaire.applique-situation",
                    "« {{version}} » ne s'applique pas à cette situation.",
                    ParametreDeRefus.texte("version", String.valueOf(version.titre())));
        }

        // Les règles du moteur valent ici comme pour l'usager : parcours recalculé au serveur,
        // obligatoires exigées, réponses hors parcours refusées. « aujourdhui() » est le jour de la saisie au
        // calendrier de l'établissement (ADR-0140) — celui qu'a lu l'appareil hors ligne, non celui du rejeu.
        ReponseQuestionnaire fiche = ReponseQuestionnaire.soumettre(version, new ReponseQuestionnaire.Soumission(
                commande.usager(), contexte.etablissement(), rempliA, contexte.identifiantUtilisateur(),
                ModeCollecte.SAISIE_INTERVENANT, commande.reponses(),
                LocalDate.ofInstant(rempliA, calendrier.horlogeDe(contexte.etablissement()).getZone())));
        if (commande.horsLigne() != null) {
            ConcordanceDesCalculs.exiger(version, commande.reponses(), fiche.reponses());
            exigerLeDossierInchange(contexte, commande, version, fiche);
        }
        depot.enregistrerReponse(fiche);
        return fiche.identifiant();
    }

    /**
     * Une valeur du dossier reprise hors ligne doit être encore celle du dossier (ADR-0143) : relue maintenant, sous les
     * droits de la personne qui synchronise, et comparée; un écart garde la saisie en conflit.
     */
    private void exigerLeDossierInchange(ContexteAutorisation contexte, Commande commande, VersionQuestionnaire version,
                                         ReponseQuestionnaire fiche) {
        Map<String, ValeurDuDossierEmportee> emportees = commande.horsLigne().dossier();
        if (emportees.isEmpty()) {
            return;
        }
        new ConcordanceDuDossier(emportees, dossier.preremplir(contexte, commande.usager(), version, horloge.instant()),
                calendrier.horlogeDe(contexte.etablissement()).getZone()).exiger(version, fiche.reponses());
    }

    /** L'instant de la saisie; l'horloge d'un appareil en avance ne date pas une fiche de l'avenir. */
    private Instant rempliA(Commande commande) {
        Instant maintenant = horloge.instant();
        return commande.horsLigne() == null || commande.horsLigne().rempliA().isAfter(maintenant) ? maintenant
                : commande.horsLigne().rempliA();
    }

    /**
     * Corrige une fiche par une fiche nouvelle du même formulaire, dans la même version, validée par le
     * même moteur (Devis 4.6). L'originale reste lisible, marquée corrigée; la correction porte son
     * auteur, son instant et le motif que la règle du formulaire a admis (Devis 4.7). Une version retirée
     * depuis se corrige encore : on corrige ce qui a été consigné, non ce qu'on consignerait aujourd'hui.
     */
    @Journalise(ActeJournalise.CORRIGER_UNE_FICHE_DE_FORMULAIRE)
    public UUID corriger(ContexteAutorisation contexte, Correction correction) {
        contexte.exigerPermission(REMPLIR, Role.ROLE_TS_INTERVENANT);
        exigerUsager(contexte, correction.usager());
        ReponseQuestionnaire originale = ficheDe(contexte, correction.usager(), correction.fiche());
        VersionQuestionnaire version = versionDe(contexte, originale);
        RegleDeConsignation regle = consignation.regles().exigerOuverte(contexte,
                NatureDeConsignation.FICHE_DE_FORMULAIRE, version.code());

        ReponseQuestionnaire corrective = ReponseQuestionnaire.soumettre(version, new ReponseQuestionnaire.Soumission(
                correction.usager(), contexte.etablissement(), horloge.instant(), contexte.identifiantUtilisateur(),
                ModeCollecte.SAISIE_INTERVENANT, correction.reponses(), calendrier.aujourdHui(contexte.etablissement())));
        CorrectionDeFiche lien = CorrectionDeFiche.corriger(originale, corrective, regle.motif(correction.motif()));
        depot.enregistrerReponse(corrective);
        consignation.corrections().consigner(lien);
        return corrective.identifiant();
    }

    /**
     * La version qui a recueilli une fiche, même retirée depuis, pour que la correction se remplisse à l'écran sur
     * les questions d'alors (Devis 4.6, US-620) : mêmes droits et même règle de consignation que la correction.
     */
    @Journalise(ActeJournalise.CONSULTER_LES_FORMULAIRES_REMPLIS)
    public VersionQuestionnaire versionDeLaFiche(ContexteAutorisation contexte, IdentifiantUsager usager, UUID fiche) {
        contexte.exigerPermission(REMPLIR, Role.ROLE_TS_INTERVENANT);
        exigerUsager(contexte, usager);
        VersionQuestionnaire version = versionDe(contexte, ficheDe(contexte, usager, fiche));
        consignation.regles().exigerOuverte(contexte, NatureDeConsignation.FICHE_DE_FORMULAIRE, version.code());
        return version;
    }

    private ReponseQuestionnaire ficheDe(ContexteAutorisation contexte, IdentifiantUsager usager, UUID fiche) {
        return depot.reponse(contexte, fiche)
                .filter(trouvee -> trouvee.usager().equals(usager))
                .orElseThrow(RemplirUnFormulaire::ficheIntrouvable);
    }

    private VersionQuestionnaire versionDe(ContexteAutorisation contexte, ReponseQuestionnaire fiche) {
        return depot.version(contexte.etablissement(), fiche.codeQuestionnaire(), fiche.numeroVersion())
                .filter(trouvee -> trouvee.destination() == Destination.INTERVENANT)
                .orElseThrow(RemplirUnFormulaire::ficheIntrouvable);
    }

    private static RessourceIntrouvable ficheIntrouvable() {
        return new RessourceIntrouvable("refus.application.questionnaire.fiche-introuvable-usager",
                "Fiche introuvable pour cet usager.");
    }

    /**
     * Fiches remplies au sujet d'un usager, les plus récentes d'abord, avec les liens de correction.
     *
     * <p>Une réponse de l'usager saisie par l'intervenant au téléphone porte le même mode de collecte;
     * c'est donc la destination de la version répondue, non le mode, qui distingue une fiche.
     */
    @Journalise(ActeJournalise.CONSULTER_LES_FORMULAIRES_REMPLIS)
    public List<VueFiche> fiches(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission(REMPLIR, Role.ROLE_TS_INTERVENANT);
        exigerUsager(contexte, usager);
        List<CorrectionDeFiche> corrections = consignation.corrections().correctionsDe(contexte, usager);
        Map<UUID, CorrectionDeFiche> parCorrective = corrections.stream()
                .collect(Collectors.toMap(CorrectionDeFiche::ficheCorrective, Function.identity()));
        // La plus récente l'emporte : les corrections arrivent des plus anciennes aux plus récentes.
        Map<UUID, UUID> derniereCorrection = corrections.stream().collect(Collectors.toMap(
                CorrectionDeFiche::ficheCorrigee, CorrectionDeFiche::ficheCorrective, (avant, apres) -> apres));
        Map<String, Boolean> motifExige = new HashMap<>();
        return depot.reponsesDe(contexte, usager, FICHES_MAXIMUM).stream()
                .map(reponse -> depot.version(contexte.etablissement(), reponse.codeQuestionnaire(),
                                reponse.numeroVersion())
                        .filter(version -> version.destination() == Destination.INTERVENANT)
                        .map(version -> {
                            Optional<CorrectionDeFiche> corrige = Optional.ofNullable(
                                    parCorrective.get(reponse.identifiant()));
                            return new VueFiche(reponse.identifiant(), reponse.codeQuestionnaire(),
                                    reponse.numeroVersion(), version.titre(), reponse.repondueA(), reponse.auteur(),
                                    reponse.reponses(), corrige.map(CorrectionDeFiche::ficheCorrigee).orElse(null),
                                    corrige.map(CorrectionDeFiche::motif).orElse(null),
                                    derniereCorrection.get(reponse.identifiant()),
                                    motifExige.computeIfAbsent(version.code(), code -> consignation.regles()
                                            .regle(contexte.etablissement(), NatureDeConsignation.FICHE_DE_FORMULAIRE,
                                                    code).motifDeCorrectionExige()));
                        }))
                .flatMap(Optional::stream)
                .toList();
    }

    private void exigerUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        usagers.parIdentifiant(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.questionnaire.usager-introuvable-etablissement",
                        "Usager introuvable dans cet établissement."));
    }
}
