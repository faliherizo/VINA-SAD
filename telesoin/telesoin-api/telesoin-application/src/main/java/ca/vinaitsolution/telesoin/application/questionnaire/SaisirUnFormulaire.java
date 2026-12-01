package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotSaisiesEnCours;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.SaisieEnCours;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import ca.vinaitsolution.telesoin.domain.questionnaire.StatutDeSaisie;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Saisie progressive des formulaires de l'intervenant (critères 4.4, 4.5 et 4.9 du Devis, ADR-0032) :
 * les formulaires applicables à la situation, l'ouverture préremplie depuis le dossier, l'enregistrement
 * au fil de la saisie, la reprise, puis la finalisation en fiche — ou l'abandon.
 *
 * <p>Le serveur fait foi : l'applicabilité est revérifiée à l'ouverture, et la finalisation refait
 * toute l'évaluation — conditions, calculs, validations croisées — quoi que l'écran ait calculé.
 */
public class SaisirUnFormulaire {

    private static final int SAISIES_LUES = 200;

    /** Les ports lus et écrits, regroupés pour garder une signature courte. */
    public record Ports(DepotQuestionnaires formulaires, DepotSaisiesEnCours saisies, DepotUsagers usagers,
                        CatalogueDesSourcesDuDossier sources, SituationsDeSaisie situations,
                        CalendrierDesEtablissements calendrier) {
    }

    private final Ports ports;
    private final ReglesDeConsignation regles;
    private final Supplier<UUID> identifiants;
    private final Clock horloge;

    /** Sans règle de consignation de l'établissement : tout formulaire applicable s'ouvre. */
    public SaisirUnFormulaire(Ports ports, Supplier<UUID> identifiants, Clock horloge) {
        this(ports, ReglesDeConsignation.AUCUNE, identifiants, horloge);
    }

    /**
     * @param regles champs d'exercice qui ouvrent chaque formulaire (Devis 4.1, ADR-0039), vérifiés à
     *               l'ouverture et à la finalisation comme à la saisie directe
     */
    public SaisirUnFormulaire(Ports ports, ReglesDeConsignation regles, Supplier<UUID> identifiants, Clock horloge) {
        this.ports = ports;
        this.regles = regles;
        this.identifiants = identifiants;
        this.horloge = horloge;
    }

    /** Une saisie et la version qu'elle remplit — ce que l'écran rend et évalue. */
    public record VueSaisie(SaisieEnCours saisie, VersionQuestionnaire version, LocalDate aujourdhui) {
    }

    /** Ce que l'ouverture demande : l'usager, le formulaire et le contexte déclaré. */
    public record Ouverture(IdentifiantUsager usager, String codeFormulaire, String contexteDIntervention) {
    }

    /** Formulaires en vigueur qui s'appliquent à cette situation (critère 4.9). */
    @Journalise(ActeJournalise.CONSULTER_LES_SAISIES_DE_FORMULAIRE)
    public List<VersionQuestionnaire> applicables(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                  String contexteDIntervention) {
        contexte.exigerPermission("questionnaires.formulaires.remplir", Role.ROLE_TS_INTERVENANT);
        exigerUsager(contexte, usager);
        SituationDeSaisie situation = ports.situations().situation(contexte, usager, contexteDIntervention);
        return ports.formulaires().enVigueurPour(contexte.etablissement(), Destination.INTERVENANT, horloge.instant())
                .stream()
                .filter(version -> version.applicabilite().estApplicableA(situation))
                .filter(version -> regles.estOuverte(contexte, NatureDeConsignation.FICHE_DE_FORMULAIRE,
                        version.code()))
                .toList();
    }

    /** Ouvre une saisie sur la version en vigueur, préremplie des données du dossier (critère 4.4). */
    @Journalise(ActeJournalise.SAISIR_UN_BROUILLON_DE_FORMULAIRE)
    public VueSaisie ouvrir(ContexteAutorisation contexte, IdentifiantUsager usager, Ouverture ouverture) {
        contexte.exigerPermission("questionnaires.formulaires.remplir", Role.ROLE_TS_INTERVENANT);
        exigerUsager(contexte, usager);
        Instant maintenant = horloge.instant();
        VersionQuestionnaire version = ports.formulaires()
                .versionEnVigueur(contexte.etablissement(), ouverture.codeFormulaire(), maintenant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.questionnaire.formulaire-introuvable-retire",
                        "Formulaire introuvable ou retiré : {{ouverture}}",
                        ParametreDeRefus.texte("ouverture", String.valueOf(ouverture.codeFormulaire()))));
        version.exigerDestination(Destination.INTERVENANT);
        regles.exigerOuverte(contexte, NatureDeConsignation.FICHE_DE_FORMULAIRE, version.code());
        List<String> motifs = version.applicabilite().motifsDeNonApplicabilite(
                ports.situations().situation(contexte, usager, ouverture.contexteDIntervention()));
        if (!motifs.isEmpty()) {
            throw new RegleMetierViolee("refus.application.questionnaire.applique-situation-2",
                    "« {{version}} » ne s'applique pas à cette situation — {{motifs}}.",
                    ParametreDeRefus.texte("version", String.valueOf(version.titre())),
                    ParametreDeRefus.texte("motifs", String.valueOf(String.join("; ", motifs))));
        }
        Map<String, OrigineDuPreremplissage> lues = ports.sources().preremplir(contexte, usager, version, maintenant);
        SaisieEnCours saisie = SaisieEnCours.ouvrir(new SaisieEnCours.Ouverture(identifiants.get(),
                contexte.etablissement(), usager, contexte.identifiantUtilisateur(),
                ouverture.contexteDIntervention(), maintenant), version, lues);
        ports.saisies().enregistrer(saisie);
        return new VueSaisie(saisie, version, ports.calendrier().aujourdHui(contexte.etablissement()));
    }

    /**
     * Les valeurs du dossier qui préremplissent les formulaires emportés dans le paquet de tournée (critère 6.8,
     * ADR-0143) : pour chaque version emportée, les seules sources que ses questions déclarent, lues sous les droits de
     * l'intervenante, comme à l'ouverture d'une saisie en ligne. C'est une lecture clinique, journalisée comme telle.
     *
     * @param versions les versions emportées, numéro par code de formulaire
     * @param lueA     instant de la composition du paquet
     * @return par code de formulaire, la valeur lue par code de question; un formulaire sans valeur à emporter n'y
     *         figure pas
     */
    @Journalise(ActeJournalise.PREREMPLIR_LES_FORMULAIRES_DE_LA_TOURNEE)
    public Map<String, Map<String, OrigineDuPreremplissage>> preremplirLaTournee(ContexteAutorisation contexte,
                                                                                 IdentifiantUsager usager,
                                                                                 Map<String, Integer> versions,
                                                                                 Instant lueA) {
        contexte.exigerPermission("questionnaires.formulaires.remplir", Role.ROLE_TS_INTERVENANT);
        exigerUsager(contexte, usager);
        Map<String, Map<String, OrigineDuPreremplissage>> parFormulaire = new LinkedHashMap<>();
        versions.forEach((code, numero) -> ports.formulaires().version(contexte.etablissement(), code, numero)
                .filter(version -> version.destination() == Destination.INTERVENANT)
                .map(version -> ports.sources().preremplir(contexte, usager, version, lueA))
                .filter(lues -> !lues.isEmpty())
                .ifPresent(lues -> parFormulaire.put(code, lues)));
        return parFormulaire;
    }

    /** Saisies en cours de l'intervenante pour cet usager — ce qu'elle peut reprendre. */
    @Journalise(ActeJournalise.CONSULTER_LES_SAISIES_DE_FORMULAIRE)
    public List<SaisieEnCours> enCours(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission("questionnaires.formulaires.remplir", Role.ROLE_TS_INTERVENANT);
        exigerUsager(contexte, usager);
        return ports.saisies().deLUsager(contexte, usager, SAISIES_LUES).stream()
                .filter(saisie -> saisie.statut() == StatutDeSaisie.EN_COURS)
                .filter(saisie -> saisie.appartientA(contexte.identifiantUtilisateur()))
                .toList();
    }

    /** Reprend une saisie, avec la version qu'elle a ouverte — même si une autre a été publiée depuis. */
    @Journalise(ActeJournalise.CONSULTER_LES_SAISIES_DE_FORMULAIRE)
    public VueSaisie reprendre(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant) {
        contexte.exigerPermission("questionnaires.formulaires.remplir", Role.ROLE_TS_INTERVENANT);
        SaisieEnCours saisie = charger(contexte, usager, identifiant);
        return new VueSaisie(saisie, versionDe(contexte, saisie), ports.calendrier().aujourdHui(contexte.etablissement()));
    }

    /** Enregistre l'état de la saisie — sauvegarde automatique comprise; rend l'instant retenu. */
    @Journalise(ActeJournalise.SAISIR_UN_BROUILLON_DE_FORMULAIRE)
    public Instant enregistrer(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant,
                               Map<String, String> reponses) {
        contexte.exigerPermission("questionnaires.formulaires.remplir", Role.ROLE_TS_INTERVENANT);
        SaisieEnCours saisie = charger(contexte, usager, identifiant);
        saisie.enregistrer(contexte.identifiantUtilisateur(), reponses, versionDe(contexte, saisie), horloge.instant());
        ports.saisies().enregistrer(saisie);
        return saisie.modifieeA();
    }

    /**
     * Finalise la saisie en fiche, après avoir retenu les dernières réponses envoyées. Refusée, elle
     * reste en cours, ses réponses enregistrées : rien n'est perdu.
     */
    @Journalise(ActeJournalise.REMPLIR_UN_FORMULAIRE)
    public UUID finaliser(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant,
                          Map<String, String> reponses) {
        contexte.exigerPermission("questionnaires.formulaires.remplir", Role.ROLE_TS_INTERVENANT);
        SaisieEnCours saisie = charger(contexte, usager, identifiant);
        VersionQuestionnaire version = versionDe(contexte, saisie);
        // La règle a pu changer depuis l'ouverture : c'est à l'entrée au dossier qu'elle fait foi.
        regles.exigerOuverte(contexte, NatureDeConsignation.FICHE_DE_FORMULAIRE, version.code());
        Instant maintenant = horloge.instant();
        if (reponses != null) {
            saisie.enregistrer(contexte.identifiantUtilisateur(), reponses, version, maintenant);
            ports.saisies().enregistrer(saisie);
        }
        ReponseQuestionnaire fiche = saisie.finaliser(contexte.identifiantUtilisateur(), version,
                ports.calendrier().aujourdHui(contexte.etablissement()), maintenant, identifiants.get());
        ports.saisies().finaliser(saisie, fiche);
        return fiche.identifiant();
    }

    /** Abandonne la saisie : rien n'entre au dossier. */
    @Journalise(ActeJournalise.SAISIR_UN_BROUILLON_DE_FORMULAIRE)
    public void abandonner(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant) {
        contexte.exigerPermission("questionnaires.formulaires.remplir", Role.ROLE_TS_INTERVENANT);
        SaisieEnCours saisie = charger(contexte, usager, identifiant);
        saisie.abandonner(contexte.identifiantUtilisateur(), horloge.instant());
        ports.saisies().enregistrer(saisie);
    }

    /** Provenance des réponses préremplies de chaque fiche finalisée de l'usager, par fiche. */
    @Journalise(ActeJournalise.CONSULTER_LES_SAISIES_DE_FORMULAIRE)
    public Map<UUID, Map<String, OrigineDuPreremplissage>> provenancesDesFiches(ContexteAutorisation contexte,
                                                                                IdentifiantUsager usager) {
        contexte.exigerPermission("questionnaires.formulaires.remplir", Role.ROLE_TS_INTERVENANT);
        exigerUsager(contexte, usager);
        Map<UUID, Map<String, OrigineDuPreremplissage>> provenances = new LinkedHashMap<>();
        ports.saisies().deLUsager(contexte, usager, SAISIES_LUES).forEach(saisie -> saisie.fiche()
                .filter(fiche -> !saisie.origines().isEmpty())
                .ifPresent(fiche -> provenances.put(fiche, saisie.origines())));
        return provenances;
    }

    private SaisieEnCours charger(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant) {
        SaisieEnCours saisie = ports.saisies().parIdentifiant(contexte, identifiant)
                .filter(trouvee -> trouvee.usager().equals(usager))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.questionnaire.saisie-introuvable-usager",
                        "Saisie introuvable pour cet usager."));
        if (!saisie.appartientA(contexte.identifiantUtilisateur())) {
            throw new AccesRefuse("refus.application.questionnaire.saisie-cours-reprise-personne-ouverte",
                    "Une saisie en cours n'est reprise que par la personne qui l'a ouverte.");
        }
        return saisie;
    }

    private VersionQuestionnaire versionDe(ContexteAutorisation contexte, SaisieEnCours saisie) {
        return ports.formulaires().version(contexte.etablissement(), saisie.codeFormulaire(), saisie.numeroVersion())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.questionnaire.version-introuvable-2",
                        "Version introuvable : {{saisie}}",
                        ParametreDeRefus.texte("saisie", String.valueOf(saisie.codeFormulaire()))));
    }

    private void exigerUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        ports.usagers().parIdentifiant(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.questionnaire.usager-introuvable-etablissement",
                        "Usager introuvable dans cet établissement."));
    }
}
