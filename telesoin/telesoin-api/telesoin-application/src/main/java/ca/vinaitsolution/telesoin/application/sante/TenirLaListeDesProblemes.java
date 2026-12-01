package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import ca.vinaitsolution.telesoin.domain.sante.Codification;
import ca.vinaitsolution.telesoin.domain.sante.DepotProblemes;
import ca.vinaitsolution.telesoin.domain.sante.ProblemeDeSante;
import ca.vinaitsolution.telesoin.domain.sante.SystemeDeCodage;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Liste des problèmes de santé d'un usager : la consigner, la résoudre, la corriger.
 *
 * <p>L'arbitrage du <strong>doublon</strong> (règle P6) vit ici et non dans l'agrégat : le savoir
 * suppose de connaître les autres problèmes du dossier, et faire porter cette responsabilité au
 * problème lui-même l'obligerait à recevoir en paramètre tous ses voisins — une signature qui ment
 * sur ce dont l'objet a besoin.
 *
 * <p>Le doublon ne se juge que sur le <em>code</em>. Deux libellés libres identiques sont acceptés :
 * le texte n'est pas une identité, et refuser dessus produirait des faux refus qu'aucune
 * intervenante ne comprendrait.
 *
 * <p><strong>Portée</strong> (FONC-T01). Lire et consigner ne s'exercent, à portée d'équipe, que sur
 * les usagers dont une équipe active de la personne est responsable ({@link PorteeDuDossier}).
 *
 * <p><strong>Champ d'exercice</strong> (Devis 4.1, US-452). Consigner, résoudre et retirer exigent qu'un champ
 * d'exercice de la personne ouvre la règle du volet, si l'établissement en a défini une.
 */
public class TenirLaListeDesProblemes {

    private static final String CONSIGNER = "dossier-sante.dossier.consigner";

    private final DepotProblemes depotProblemes;
    private final PorteeDuDossier portee;
    private final ReglesDeConsignation regles;
    private final Clock horloge;

    /** Sans règle de consignation : la permission seule décide, comme avant US-452. */
    public TenirLaListeDesProblemes(DepotProblemes depotProblemes, PorteeDuDossier portee, Clock horloge) {
        this(depotProblemes, portee, ReglesDeConsignation.AUCUNE, horloge);
    }

    public TenirLaListeDesProblemes(DepotProblemes depotProblemes, PorteeDuDossier portee,
                                    ReglesDeConsignation regles, Clock horloge) {
        this.depotProblemes = depotProblemes;
        this.portee = portee;
        this.regles = regles;
        this.horloge = horloge;
    }

    public record Consignation(IdentifiantUsager usager, String libelle, SystemeDeCodage systeme,
                               String code, Instant constateA, String precision) {
    }

    public record Resolution(UUID probleme, Instant resoluA) {
    }

    public record SignalementDErreur(UUID probleme, String motif) {
    }

    /**
     * Problèmes du dossier, les actifs d'abord, puis les résolus, puis ceux consignés par erreur.
     *
     * <p>Le tri n'est pas décoratif : la situation clinique courante doit se lire sans dépliage, et
     * une liste triée par date seule y noierait un problème actif de 2019 sous trois problèmes
     * résolus de 2027.
     */
    public List<VuesDuDossierDeSante.VueProbleme> consulter(ContexteAutorisation contexte,
                                                             IdentifiantUsager usager) {
        exigerLaLecture(contexte, usager);
        return depotProblemes.duDossier(contexte, usager).stream()
                .sorted(Comparator.comparingInt(TenirLaListeDesProblemes::rangDAffichage)
                        .thenComparing(Comparator.comparing(ProblemeDeSante::constateA).reversed()))
                .map(VuesDuDossierDeSante::versVue)
                .toList();
    }

    private static int rangDAffichage(ProblemeDeSante probleme) {
        return switch (probleme.statut()) {
            case ACTIF -> 0;
            case RESOLU -> 1;
            case ERRONE -> 2;
        };
    }

    @Journalise(ActeJournalise.CONSIGNER_PROBLEME_DE_SANTE)
    public VuesDuDossierDeSante.VueProbleme consigner(ContexteAutorisation contexte,
                                                       Consignation commande) {
        contexte.exigerPermission("dossier-sante.dossier.consigner", Role.ROLE_TS_INTERVENANT);
        regles.exigerOuverte(contexte, NatureDeConsignation.PROBLEME_DE_SANTE, NatureDeConsignation.REFERENCE_DU_VOLET);
        UsagerInscrit inscrit = portee.exigerLEcriture(contexte, CONSIGNER, commande.usager());
        Instant maintenant = horloge.instant();

        Codification codification = codification(commande);
        ProblemeDeSante probleme = ProblemeDeSante.consigner(
                new ProblemeDeSante.Description(inscrit.usager(), inscrit.etablissement(),
                        commande.libelle(), codification, commande.constateA(),
                        commande.precision()),
                contexte.identifiantUtilisateur(), maintenant);

        exigerLAbsenceDeDoublon(contexte, inscrit.usager(), probleme);
        depotProblemes.enregistrer(probleme);
        return VuesDuDossierDeSante.versVue(probleme);
    }

    private Codification codification(Consignation commande) {
        boolean systemeFourni = commande.systeme() != null;
        boolean codeFourni = commande.code() != null && !commande.code().isBlank();
        if (!systemeFourni && !codeFourni) {
            return null;
        }
        if (systemeFourni != codeFourni) {
            throw new RegleMetierViolee(
                    "refus.application.sante.codage-donne-entier-tout-code-sans-terminologie", "Le codage se donne entier ou pas du tout : un code sans terminologie ne se "
                            + "résout pas, une terminologie sans code ne désigne rien.");
        }
        return new Codification(commande.systeme(), commande.code());
    }

    private void exigerLAbsenceDeDoublon(ContexteAutorisation contexte, IdentifiantUsager usager,
                                         ProblemeDeSante candidat) {
        Optional<String> cle = candidat.cleDeDoublon();
        if (cle.isEmpty()) {
            return;
        }
        boolean dejaActif = depotProblemes.duDossier(contexte, usager).stream()
                .filter(ProblemeDeSante::estActif)
                .anyMatch(existant -> existant.cleDeDoublon().filter(cle.get()::equals).isPresent());
        if (dejaActif) {
            throw new RegleMetierViolee("refus.application.sante.probleme-deja-actif-dossier-sous-meme-code",
                    "Ce problème est déjà actif au dossier sous le même code ({{cle}}). Le consigner deux fois ferait compter cette personne deux fois dans une cohorte.",
                    ParametreDeRefus.texte("cle", String.valueOf(cle.get())));
        }
    }

    @Journalise(ActeJournalise.RESOUDRE_PROBLEME_DE_SANTE)
    public VuesDuDossierDeSante.VueProbleme resoudre(ContexteAutorisation contexte,
                                                      Resolution commande) {
        contexte.exigerPermission("dossier-sante.dossier.consigner", Role.ROLE_TS_INTERVENANT);
        regles.exigerOuverte(contexte, NatureDeConsignation.PROBLEME_DE_SANTE, NatureDeConsignation.REFERENCE_DU_VOLET);
        ProblemeDeSante probleme = charger(contexte, commande.probleme());
        probleme.resoudre(commande.resoluA(), contexte.identifiantUtilisateur(), horloge.instant());
        depotProblemes.enregistrer(probleme);
        return VuesDuDossierDeSante.versVue(probleme);
    }

    @Journalise(ActeJournalise.RESOUDRE_PROBLEME_DE_SANTE)
    public VuesDuDossierDeSante.VueProbleme signalerUneErreur(ContexteAutorisation contexte,
                                                               SignalementDErreur commande) {
        contexte.exigerPermission("dossier-sante.dossier.consigner", Role.ROLE_TS_INTERVENANT);
        regles.exigerOuverte(contexte, NatureDeConsignation.PROBLEME_DE_SANTE, NatureDeConsignation.REFERENCE_DU_VOLET);
        ProblemeDeSante probleme = charger(contexte, commande.probleme());
        probleme.marquerErrone(commande.motif(), contexte.identifiantUtilisateur(),
                horloge.instant());
        depotProblemes.enregistrer(probleme);
        return VuesDuDossierDeSante.versVue(probleme);
    }

    private ProblemeDeSante charger(ContexteAutorisation contexte, UUID identifiant) {
        ProblemeDeSante probleme = depotProblemes.parIdentifiant(contexte, identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.sante.probleme-sante-introuvable",
                        "Problème de santé introuvable."));
        contexte.exigerMemeEtablissement(probleme.etablissement());
        portee.exiger(contexte, CONSIGNER, probleme.usager());
        return probleme;
    }

    private void exigerLaLecture(ContexteAutorisation contexte, IdentifiantUsager usager) {
        portee.exigerLAcces(contexte, usager, AccesAuDossier.Action.CONSULTER);
    }
}
