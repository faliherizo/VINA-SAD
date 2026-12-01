package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import ca.vinaitsolution.telesoin.domain.sante.AllergieOuIntolerance;
import ca.vinaitsolution.telesoin.domain.sante.DepotAllergies;
import ca.vinaitsolution.telesoin.domain.sante.DepotMedication;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import ca.vinaitsolution.telesoin.domain.sante.ProduitDuRepertoire;
import ca.vinaitsolution.telesoin.domain.sante.RepertoireDesProduits;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Profil médicamenteux : ce que la personne prend, depuis quand, et pourquoi elle a cessé.
 *
 * <p>Deux arbitrages vivent ici parce qu'ils supposent de connaître autre chose que la ligne
 * elle-même :
 *
 * <ul>
 *   <li><strong>M5 — pas deux lignes actives pour le même produit.</strong> C'est la duplication de
 *       dose, le défaut le plus dangereux d'un profil médicamenteux, et le plus facile à créer :
 *       il suffit que deux personnes consignent la même ordonnance à une heure d'intervalle ;</li>
 *   <li><strong>M6 — pas de produit auquel la personne est allergique</strong>, sauf dérogation
 *       <em>motivée</em>. Refuser sèchement serait faux — la désensibilisation existe — mais
 *       laisser passer en silence serait pire.</li>
 * </ul>
 *
 * <p><strong>Portée</strong> (FONC-T01). Lire, consigner et arrêter ne s'exercent, à portée d'équipe,
 * que sur les usagers dont une équipe active de la personne est responsable.
 *
 * <p><strong>Champ d'exercice</strong> (Devis 4.1, US-452). Consigner et arrêter exigent qu'un champ d'exercice
 * de la personne ouvre la règle du volet, si l'établissement en a défini une.
 */
public class TenirLeProfilMedicamenteux {

    private static final String CONSIGNER = "dossier-sante.dossier.consigner";
    private static final int PRODUITS_PROPOSES = 20;
    private static final int LONGUEUR_MINIMALE_DE_RECHERCHE = 3;

    private final DepotMedication depotMedication;
    private final DepotAllergies depotAllergies;
    private final RepertoireDesProduits repertoire;
    private final PorteeDuDossier portee;
    private final ConsulterLesReferentiels referentiels;
    private final ReglesDeConsignation regles;
    private final Clock horloge;

    /** Les dépendances, regroupées : le référentiel des voies s'ajoute aux dépôts (FONC-T03). */
    public record Sources(DepotMedication depotMedication, DepotAllergies depotAllergies,
                          RepertoireDesProduits repertoire, PorteeDuDossier portee,
                          ConsulterLesReferentiels referentiels, ReglesDeConsignation regles) {

        /** Sans règle de consignation : la permission seule décide, comme avant US-452. */
        public Sources(DepotMedication depotMedication, DepotAllergies depotAllergies,
                       RepertoireDesProduits repertoire, PorteeDuDossier portee,
                       ConsulterLesReferentiels referentiels) {
            this(depotMedication, depotAllergies, repertoire, portee, referentiels, ReglesDeConsignation.AUCUNE);
        }
    }

    public TenirLeProfilMedicamenteux(Sources sources, Clock horloge) {
        this.depotMedication = sources.depotMedication();
        this.depotAllergies = sources.depotAllergies();
        this.repertoire = sources.repertoire();
        this.portee = sources.portee();
        this.referentiels = sources.referentiels();
        this.regles = sources.regles();
        this.horloge = horloge;
    }

    public record Consignation(IdentifiantUsager usager, String codeProduit, String denomination,
                               String posologie, UUID voie,
                               UUID source, String prescripteur, Instant debutA,
                               String derogationAllergie) {
    }

    public record Arret(UUID ligne, Instant finA, String motif) {
    }

    public record VueProduit(String code, String libelle, String nomGenerique, boolean actif) {
    }

    public List<VuesDuDossierDeSante.VueMedication> consulter(ContexteAutorisation contexte,
                                                               IdentifiantUsager usager) {
        exigerLaLecture(contexte, usager);
        ListesDeLaMedication listes = ListesDeLaMedication.de(referentiels, contexte.etablissement());
        return depotMedication.duDossier(contexte, usager).stream()
                // Les lignes actives d'abord : c'est ce que la personne prend aujourd'hui, et c'est
                // la seule question qu'on pose à un profil médicamenteux en situation d'urgence.
                .sorted(Comparator.comparing(LigneDeMedication::estActive).reversed()
                        .thenComparing(Comparator.comparing(LigneDeMedication::debutA).reversed()))
                .map(ligne -> VuesDuDossierDeSante.versVue(ligne, listes))
                .toList();
    }

    /**
     * Autocomplétion sur le répertoire.
     *
     * <p>Trois caractères au minimum : en deçà, la liste rendue est trop longue pour être lue, et la
     * personne finit par choisir la première ligne — ce qui est exactement le geste que
     * l'autocomplétion devait éviter.
     */
    public List<VueProduit> chercherUnProduit(ContexteAutorisation contexte, String terme) {
        contexte.exigerPermission("dossier-sante.dossier.consulter",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        if (terme == null || terme.strip().length() < LONGUEUR_MINIMALE_DE_RECHERCHE) {
            return List.of();
        }
        return repertoire.rechercher(terme.strip(), PRODUITS_PROPOSES).stream()
                .map(produit -> new VueProduit(produit.code(), produit.libelleComplet(),
                        produit.nomGeneriqueEventuel().orElse(null), produit.actif()))
                .toList();
    }

    @Journalise(ActeJournalise.CONSIGNER_MEDICATION)
    public List<VuesDuDossierDeSante.VueMedication> consigner(ContexteAutorisation contexte,
                                                               Consignation commande) {
        contexte.exigerPermission("dossier-sante.dossier.consigner", Role.ROLE_TS_INTERVENANT);
        regles.exigerOuverte(contexte, NatureDeConsignation.MEDICATION, NatureDeConsignation.REFERENCE_DU_VOLET);
        UsagerInscrit inscrit = portee.exigerLEcriture(contexte, CONSIGNER, commande.usager());
        Instant maintenant = horloge.instant();

        String denomination = denomination(commande);
        exigerLAbsenceDAllergie(contexte, commande, denomination);

        // Une voie ou une source désactivée reste lisible sur les lignes passées, mais ne se choisit
        // plus. La source lue accompagne la prescription : son attribut décide du prescripteur.
        ValeurDeReferentiel source = referentiels.exigerActive(contexte.etablissement(),
                LigneDeMedication.REFERENTIEL_DE_LA_SOURCE, commande.source());
        LigneDeMedication ligne = LigneDeMedication.consigner(
                new LigneDeMedication.Prescription(inscrit.usager(), inscrit.etablissement(),
                        commande.codeProduit(), denomination, commande.posologie(),
                        referentiels.exigerActive(contexte.etablissement(), LigneDeMedication.REFERENTIEL_DE_LA_VOIE,
                                commande.voie()).id(),
                        source.id(), commande.prescripteur(), commande.debutA()),
                source, new LigneDeMedication.Consignation(contexte.identifiantUtilisateur(), maintenant,
                        commande.derogationAllergie()));

        exigerLAbsenceDeDoublon(contexte, commande.usager(), ligne);
        depotMedication.enregistrer(ligne);
        return consulter(contexte, commande.usager());
    }

    /**
     * Dénomination retenue : celle du répertoire si le produit y figure, celle saisie sinon.
     *
     * <p>Reprendre la dénomination du répertoire évite qu'un même produit s'écrive de quatre façons
     * dans quatre dossiers. La saisie libre demeure entière pour un produit absent — nouveau,
     * magistral, importé — sans quoi le dossier perdrait un médicament réellement pris.
     */
    private String denomination(Consignation commande) {
        if (commande.codeProduit() == null || commande.codeProduit().isBlank()) {
            return commande.denomination();
        }
        return repertoire.parCode(commande.codeProduit())
                .map(ProduitDuRepertoire::libelleComplet)
                .orElse(commande.denomination());
    }

    private void exigerLAbsenceDAllergie(ContexteAutorisation contexte, Consignation commande,
                                         String denomination) {
        ListesDesAllergies listes = ListesDesAllergies.de(referentiels, contexte.etablissement());
        Optional<AllergieOuIntolerance> opposee =
                depotAllergies.duDossier(contexte, commande.usager()).stream()
                        .filter(allergie -> allergie.sOpposeA(denomination, listes.categorie(allergie)))
                        .findFirst();
        if (opposee.isEmpty()) {
            return;
        }
        boolean derogationMotivee = commande.derogationAllergie() != null
                && !commande.derogationAllergie().isBlank();
        if (derogationMotivee) {
            return;
        }
        AllergieOuIntolerance allergie = opposee.get();
        throw new RegleMetierViolee("refus.application.sante.personne-presente-allergie-consigner-produit-malgre-tout",
                "Cette personne présente une allergie à « {{allergie}} » ({{french}}). Pour consigner ce produit malgré tout, motivez la dérogation.",
                ParametreDeRefus.texte("allergie", String.valueOf(allergie.substance())),
                ParametreDeRefus.texte("french", String.valueOf(listes.criticite(allergie).libelles().francais()
                                .toLowerCase(java.util.Locale.FRENCH))));
    }

    private void exigerLAbsenceDeDoublon(ContexteAutorisation contexte, IdentifiantUsager usager,
                                         LigneDeMedication candidate) {
        boolean dejaActive = depotMedication.duDossier(contexte, usager).stream()
                .filter(LigneDeMedication::estActive)
                .anyMatch(existante -> existante.cleDeDoublon().equals(candidate.cleDeDoublon()));
        if (dejaActive) {
            throw new RegleMetierViolee("refus.application.sante.figure-deja-parmi-traitements-actifs-deux-lignes",
                    "« {{candidate}} » figure déjà parmi les traitements actifs. Deux lignes actives pour le même produit exposent à une dose double.",
                    ParametreDeRefus.texte("candidate", String.valueOf(candidate.denominationSaisie())));
        }
    }

    @Journalise(ActeJournalise.ARRETER_MEDICATION)
    public List<VuesDuDossierDeSante.VueMedication> arreter(ContexteAutorisation contexte,
                                                             Arret commande) {
        contexte.exigerPermission("dossier-sante.dossier.consigner", Role.ROLE_TS_INTERVENANT);
        regles.exigerOuverte(contexte, NatureDeConsignation.MEDICATION, NatureDeConsignation.REFERENCE_DU_VOLET);
        LigneDeMedication ligne = depotMedication.parIdentifiant(contexte, commande.ligne())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.sante.ligne-medication-introuvable",
                        "Ligne de médication introuvable."));
        contexte.exigerMemeEtablissement(ligne.etablissement());
        portee.exiger(contexte, CONSIGNER, ligne.usager());

        ligne.arreter(commande.finA(), commande.motif(), contexte.identifiantUtilisateur(),
                horloge.instant());
        depotMedication.enregistrer(ligne);
        return consulter(contexte, ligne.usager());
    }

    private void exigerLaLecture(ContexteAutorisation contexte, IdentifiantUsager usager) {
        portee.exigerLAcces(contexte, usager, AccesAuDossier.Action.CONSULTER);
    }
}
