package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import ca.vinaitsolution.telesoin.domain.sante.DepotAllergies;
import ca.vinaitsolution.telesoin.domain.sante.DepotConsultations;
import ca.vinaitsolution.telesoin.domain.sante.DepotMedication;
import ca.vinaitsolution.telesoin.domain.sante.DepotProblemes;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import ca.vinaitsolution.telesoin.domain.sante.ProblemeDeSante;
import ca.vinaitsolution.telesoin.domain.sante.SignesVitaux;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Consultations du dossier : les consigner, les conclure, les rectifier.
 *
 * <p>La clôture <strong>fige le contexte clinique</strong> (décision AD-34) : les problèmes actifs,
 * la médication active et les allergies, tels qu'ils étaient connus à ce moment-là. Sans cette
 * copie, résoudre un problème aujourd'hui ferait disparaître de la consultation de mars le problème
 * sur lequel la décision reposait — et le dossier mentirait sur ce qui était su.
 *
 * <p>La copie est faite à la <em>clôture</em> et non à l'ouverture : entre les deux, l'intervenante
 * consigne souvent un problème ou un médicament qu'elle vient d'apprendre, et le figer trop tôt
 * manquerait précisément ce que la consultation a découvert.
 *
 * <p><strong>Portée</strong> (FONC-T01). Lire, consigner et clore ne s'exercent, à portée d'équipe,
 * que sur les usagers dont une équipe active de la personne est responsable.
 *
 * <p><strong>Champ d'exercice</strong> (Devis 4.1, US-452). Consigner, rectifier et conclure exigent qu'un champ
 * d'exercice de la personne ouvre la règle du volet, si l'établissement en a défini une.
 */
public class TenirLesConsultations {

    private static final int CONSULTATIONS_MAXIMUM = 50;
    private static final String CONSIGNER = "dossier-sante.dossier.consigner";

    private final DepotConsultations depotConsultations;
    private final DepotProblemes depotProblemes;
    private final DepotMedication depotMedication;
    private final DepotAllergies depotAllergies;
    private final PorteeDuDossier portee;
    private final ConsulterLesReferentiels referentiels;
    private final ReglesDeConsignation regles;
    private final Clock horloge;

    /** Les sources du cas d'utilisation, regroupées : six dépendances se permuteraient. */
    public record Sources(DepotConsultations depotConsultations, DepotProblemes depotProblemes,
                          DepotMedication depotMedication, DepotAllergies depotAllergies,
                          PorteeDuDossier portee, ConsulterLesReferentiels referentiels,
                          ReglesDeConsignation regles) {

        /** Sans règle de consignation : la permission seule décide, comme avant US-452. */
        public Sources(DepotConsultations depotConsultations, DepotProblemes depotProblemes,
                       DepotMedication depotMedication, DepotAllergies depotAllergies,
                       PorteeDuDossier portee, ConsulterLesReferentiels referentiels) {
            this(depotConsultations, depotProblemes, depotMedication, depotAllergies, portee, referentiels,
                    ReglesDeConsignation.AUCUNE);
        }
    }

    public TenirLesConsultations(Sources sources, Clock horloge) {
        this.depotConsultations = sources.depotConsultations();
        this.depotProblemes = sources.depotProblemes();
        this.depotMedication = sources.depotMedication();
        this.depotAllergies = sources.depotAllergies();
        this.portee = sources.portee();
        this.referentiels = sources.referentiels();
        this.regles = sources.regles();
        this.horloge = horloge;
    }

    public record Consignation(IdentifiantUsager usager, UUID type, String motif,
                               Instant realiseeA, SignesVitaux signesVitaux, String referentielCode,
                               String referentielTitre, Integer referentielVersion,
                               UUID consultationRectifiee) {
    }

    public record Cloture(UUID consultation, String constat, UUID niveauDUrgence,
                          String suite) {
    }

    public List<VuesDuDossierDeSante.VueConsultation> consulter(ContexteAutorisation contexte,
                                                                 IdentifiantUsager usager) {
        exigerLaLecture(contexte, usager);
        LibellesDesConsultations libelles = LibellesDesConsultations.de(referentiels, contexte.etablissement());
        return depotConsultations.duDossier(contexte, usager, CONSULTATIONS_MAXIMUM).stream()
                .map(consultation -> VuesDuDossierDeSante.versVue(consultation, libelles))
                .toList();
    }

    @Journalise(ActeJournalise.CONSIGNER_CONSULTATION)
    public VuesDuDossierDeSante.VueConsultation consigner(ContexteAutorisation contexte,
                                                           Consignation commande) {
        contexte.exigerPermission("dossier-sante.dossier.consigner", Role.ROLE_TS_INTERVENANT);
        regles.exigerOuverte(contexte, NatureDeConsignation.CONSULTATION, NatureDeConsignation.REFERENCE_DU_VOLET);
        UsagerInscrit inscrit = portee.exigerLEcriture(contexte, CONSIGNER, commande.usager());
        Instant maintenant = horloge.instant();

        Consultation rectifiee = commande.consultationRectifiee() == null ? null
                : charger(contexte, commande.consultationRectifiee());

        // Une valeur désactivée reste lisible sur les consultations passées, mais ne se choisit plus.
        IdentifiantValeur type = referentiels.exigerActive(contexte.etablissement(), Consultation.REFERENTIEL_DU_TYPE,
                commande.type()).id();
        SignesVitaux signes = commande.signesVitaux() == null ? SignesVitaux.aucun() : commande.signesVitaux();
        signes.voieEventuelle().ifPresent(voie -> referentiels.exigerActive(contexte.etablissement(),
                SignesVitaux.REFERENTIEL_DE_LA_VOIE, voie.valeur()));
        Consultation consultation = Consultation.consigner(new Consultation.Ouverture(
                inscrit.usager(), inscrit.etablissement(), type, commande.motif(),
                commande.realiseeA(), contexte.identifiantUtilisateur(),
                signes,
                referentiel(commande), commande.consultationRectifiee()), maintenant);

        depotConsultations.enregistrer(consultation);

        if (rectifiee != null) {
            // Marquée après l'enregistrement de la rectification : si celle-ci était refusée, la
            // consultation d'origine resterait celle qui fait foi, plutôt que d'être rayée au
            // profit d'un remplaçant qui n'existe pas.
            rectifiee.marquerRectifieePar(consultation.identifiant());
            depotConsultations.enregistrer(rectifiee);
        }
        return VuesDuDossierDeSante.versVue(consultation, LibellesDesConsultations.de(referentiels, contexte.etablissement()));
    }

    private Consultation.ReferentielApplique referentiel(Consignation commande) {
        if (commande.referentielCode() == null || commande.referentielCode().isBlank()) {
            return null;
        }
        return new Consultation.ReferentielApplique(commande.referentielCode(),
                commande.referentielTitre(),
                commande.referentielVersion() == null ? 1 : commande.referentielVersion());
    }

    @Journalise(ActeJournalise.CLORE_CONSULTATION)
    public VuesDuDossierDeSante.VueConsultation clore(ContexteAutorisation contexte,
                                                       Cloture commande) {
        contexte.exigerPermission("dossier-sante.dossier.consigner", Role.ROLE_TS_INTERVENANT);
        regles.exigerOuverte(contexte, NatureDeConsignation.CONSULTATION, NatureDeConsignation.REFERENCE_DU_VOLET);
        Consultation consultation = charger(contexte, commande.consultation());

        // Le niveau se lit dans le référentiel : son attribut « exige une suite » décide, et une
        // valeur désactivée ne se choisit plus — elle reste lisible sur les consultations closes.
        consultation.clore(
                new Consultation.Conclusion(commande.constat(),
                        commande.niveauDUrgence() == null ? null : referentiels.exigerActive(contexte.etablissement(),
                                Consultation.REFERENTIEL_DU_NIVEAU_D_URGENCE, commande.niveauDUrgence()),
                        commande.suite()),
                figerLeContexte(contexte, consultation.usager()),
                horloge.instant());

        depotConsultations.enregistrer(consultation);
        return VuesDuDossierDeSante.versVue(consultation, LibellesDesConsultations.de(referentiels, contexte.etablissement()));
    }

    /**
     * Instantané du dossier au moment de la clôture.
     *
     * <p>Rendu textuel plutôt que par identifiants : la copie doit rester lisible dans dix ans, même
     * si le problème a été fusionné, le produit retiré du répertoire ou l'allergie infirmée.
     */
    private Consultation.ContexteFige figerLeContexte(ContexteAutorisation contexte,
                                                      IdentifiantUsager usager) {
        List<String> problemes = depotProblemes.duDossier(contexte, usager).stream()
                .filter(ProblemeDeSante::estActif)
                .map(probleme -> probleme.codification()
                        .map(codification -> "%s (%s)".formatted(probleme.libelle(), codification))
                        .orElse(probleme.libelle()))
                .toList();

        List<String> medication = depotMedication.duDossier(contexte, usager).stream()
                .filter(LigneDeMedication::estActive)
                .map(ligne -> "%s — %s".formatted(ligne.denominationSaisie(), ligne.posologie()))
                .toList();

        // Le libellé de la criticité est copié tel qu'il est à la clôture : renommé plus tard,
        // il ne réécrit pas ce qui était su ce jour-là.
        ListesDesAllergies listes = ListesDesAllergies.de(referentiels, contexte.etablissement());
        List<String> allergies = depotAllergies.duDossier(contexte, usager).stream()
                .filter(allergie -> allergie.statut().estOpposable())
                .sorted(listes.laPlusGraveDAbord())
                .map(listes::substanceEtCriticite)
                .toList();

        return new Consultation.ContexteFige(problemes, medication, allergies);
    }

    private Consultation charger(ContexteAutorisation contexte, UUID identifiant) {
        Consultation consultation = depotConsultations.parIdentifiant(contexte, identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.sante.consultation-introuvable",
                        "Consultation introuvable."));
        contexte.exigerMemeEtablissement(consultation.etablissement());
        portee.exiger(contexte, CONSIGNER, consultation.usager());
        return consultation;
    }

    private void exigerLaLecture(ContexteAutorisation contexte, IdentifiantUsager usager) {
        portee.exigerLAcces(contexte, usager, AccesAuDossier.Action.CONSULTER);
    }
}
